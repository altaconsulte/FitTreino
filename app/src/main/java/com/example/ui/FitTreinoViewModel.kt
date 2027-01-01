package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConflictAction
import com.example.data.FitTreinoRepository
import com.example.data.JsonSerialization
import com.example.model.ActiveExercise
import com.example.model.ActiveWorkout
import com.example.model.BodyRecord
import com.example.model.Exercise
import com.example.model.ExerciseLog
import com.example.model.MuscleGroup
import com.example.model.SetDraft
import com.example.model.Visit
import com.example.model.VisitFilter
import com.example.model.Workout
import com.example.model.WorkoutEvaluation
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSession
import com.example.model.WorkoutSharePackage
import com.example.model.toggleComboWithNext
import com.example.model.withCleanCombos
import com.example.ui.theme.ThemeMode
import com.example.util.Limits
import com.example.util.QrCodeHelper
import com.example.util.alphabetical
import com.example.util.formatCarga
import com.example.util.matching
import com.example.util.needsBackup
import com.example.util.nowMinutes
import com.example.util.readTextLimited
import com.example.util.todayIso
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BottomTab(val title: String) {
    TREINOS("Treinos"),
    EXERCICIOS("Exercícios"),
    VISITAS("Visitas"),
    COMPARTILHAR("Compartilhar")
}

/** Aviso no rodapé. Com [onUndo], oferece voltar atrás. */
class Feedback(val message: String, val onUndo: (() -> Unit)? = null)

/** Registro do histórico em correção, com os textos dos campos como no treino em andamento. */
data class SessionDraft(
    val original: WorkoutSession,
    val data: String,
    val inicio: Int,
    val observacao: String,
    val exercicios: List<ActiveExercise>
) {
    /** O registro corrigido, ou null se não sobrou nenhuma série. */
    fun toSession(): WorkoutSession? {
        val logs = exercicios
            .map { ExerciseLog(it.exercicioId, it.nome, it.doneSets(), it.unidade) }
            .filter { it.series.isNotEmpty() }
        return original.copy(data = data, inicio = inicio, observacao = observacao.trim(), exercicios = logs)
            .takeIf { logs.isNotEmpty() }
    }

    companion object {
        fun of(session: WorkoutSession) = SessionDraft(
            original = session,
            data = session.data,
            inicio = session.inicio,
            observacao = session.observacao,
            exercicios = session.exercicios.map { log ->
                val sets = log.series.map { SetDraft(it.repeticoes?.toString().orEmpty(), it.carga?.formatCarga().orEmpty()) }
                ActiveExercise(log.exercicioId, log.nome, sets.lastOrNull() ?: SetDraft(), sets, unidade = log.unidade)
            }
        )
    }
}

class FitTreinoViewModel(application: Application) : AndroidViewModel(application) {

    val repository = FitTreinoRepository(application)

    private val settings = application.getSharedPreferences("fittreino_settings", Context.MODE_PRIVATE)

    // Navigation & Theme
    private val _currentTab = MutableStateFlow(BottomTab.TREINOS)
    val currentTab: StateFlow<BottomTab> = _currentTab.asStateFlow()

    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.find { it.name == settings.getString(KEY_THEME, null) } ?: ThemeMode.SYSTEM
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    // Channel: a mensagem espera a tela voltar (rotação, por exemplo) em vez de se perder
    private val _userFeedback = Channel<Feedback>(Channel.BUFFERED)
    val userFeedback: Flow<Feedback> = _userFeedback.receiveAsFlow()

    // Exercise Library Filtering & Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedMuscleFilter = MutableStateFlow<MuscleGroup?>(null)
    val selectedMuscleFilter: StateFlow<MuscleGroup?> = _selectedMuscleFilter.asStateFlow()

    val filteredExercises: StateFlow<List<Exercise>> = combine(
        repository.exercises,
        _searchQuery,
        _selectedMuscleFilter
    ) { list, query, filter ->
        list.matching(query, filter).alphabetical()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.exercises.value.alphabetical())

    // Exercise Dialogs State
    private val _showExerciseEditor = MutableStateFlow(false)
    val showExerciseEditor: StateFlow<Boolean> = _showExerciseEditor.asStateFlow()

    private val _exerciseEditing = MutableStateFlow<Exercise?>(null)
    val exerciseEditing: StateFlow<Exercise?> = _exerciseEditing.asStateFlow()

    /** Nome e grupo com que um exercício novo começa preenchido. */
    private val _newExerciseStart = MutableStateFlow<Pair<String, MuscleGroup?>>("" to null)
    val newExerciseStart: StateFlow<Pair<String, MuscleGroup?>> = _newExerciseStart.asStateFlow()

    // Exercise Deletion Conflict
    private val _exercisePendingDelete = MutableStateFlow<Exercise?>(null)
    val exercisePendingDelete: StateFlow<Exercise?> = _exercisePendingDelete.asStateFlow()

    private val _deletionConflictWorkouts = MutableStateFlow<List<Workout>>(emptyList())
    val deletionConflictWorkouts: StateFlow<List<Workout>> = _deletionConflictWorkouts.asStateFlow()

    private val _exerciseToReplace = MutableStateFlow<Exercise?>(null)
    val exerciseToReplace: StateFlow<Exercise?> = _exerciseToReplace.asStateFlow()

    // Workout Editor State
    private val _showWorkoutEditor = MutableStateFlow(false)
    val showWorkoutEditor: StateFlow<Boolean> = _showWorkoutEditor.asStateFlow()

    private val _editingWorkout = MutableStateFlow<Workout?>(null)
    val editingWorkout: StateFlow<Workout?> = _editingWorkout.asStateFlow()

    private val _editorWorkoutName = MutableStateFlow("")
    val editorWorkoutName: StateFlow<String> = _editorWorkoutName.asStateFlow()

    private val _editorWorkoutDesc = MutableStateFlow("")
    val editorWorkoutDesc: StateFlow<String> = _editorWorkoutDesc.asStateFlow()

    private val _editorWorkoutRefs = MutableStateFlow<List<WorkoutExerciseRef>>(emptyList())
    val editorWorkoutRefs: StateFlow<List<WorkoutExerciseRef>> = _editorWorkoutRefs.asStateFlow()

    private val _showExercisePickerForWorkout = MutableStateFlow(false)
    val showExercisePickerForWorkout: StateFlow<Boolean> = _showExercisePickerForWorkout.asStateFlow()

    private val _pickerSelection = MutableStateFlow<Set<String>>(emptySet())
    val pickerSelection: StateFlow<Set<String>> = _pickerSelection.asStateFlow()

    /** Exercícios criados sem sair da escolha, do mais novo para o mais antigo. */
    private val _createdInPicker = MutableStateFlow<List<String>>(emptyList())
    val createdInPicker: StateFlow<List<String>> = _createdInPicker.asStateFlow()

    // Workout Deletion Dialog
    private val _workoutPendingDelete = MutableStateFlow<Workout?>(null)
    val workoutPendingDelete: StateFlow<Workout?> = _workoutPendingDelete.asStateFlow()

    // Visualização do treino, somente leitura
    private val _viewingWorkout = MutableStateFlow<Workout?>(null)
    val viewingWorkout: StateFlow<Workout?> = _viewingWorkout.asStateFlow()

    // Treino em andamento e evolução
    private val _showActiveWorkout = MutableStateFlow(false)
    val showActiveWorkout: StateFlow<Boolean> = _showActiveWorkout.asStateFlow()

    private val _showProgress = MutableStateFlow(false)
    val showProgress: StateFlow<Boolean> = _showProgress.asStateFlow()

    // Visitas
    private val _visitFilter = MutableStateFlow(VisitFilter())
    val visitFilter: StateFlow<VisitFilter> = _visitFilter.asStateFlow()

    private val _showVisitEditor = MutableStateFlow(false)
    val showVisitEditor: StateFlow<Boolean> = _showVisitEditor.asStateFlow()

    private val _visitEditing = MutableStateFlow<Visit?>(null)
    val visitEditing: StateFlow<Visit?> = _visitEditing.asStateFlow()

    // Correção de um treino feito
    private val _sessionDraft = MutableStateFlow<SessionDraft?>(null)
    val sessionDraft: StateFlow<SessionDraft?> = _sessionDraft.asStateFlow()

    // Peso e medidas
    private val _showBodyEditor = MutableStateFlow(false)
    val showBodyEditor: StateFlow<Boolean> = _showBodyEditor.asStateFlow()

    private val _bodyEditing = MutableStateFlow<BodyRecord?>(null)
    val bodyEditing: StateFlow<BodyRecord?> = _bodyEditing.asStateFlow()

    // Lembrete de backup
    private val _lastBackup = MutableStateFlow(settings.getString(KEY_LAST_BACKUP, null))

    /** aaaa-mm-dd, ou null se nunca foi feito neste celular. */
    val lastBackup: StateFlow<String?> = _lastBackup.asStateFlow()

    private val backupSnoozed = MutableStateFlow(settings.getString(KEY_BACKUP_SNOOZED, null))

    val showBackupReminder: StateFlow<Boolean> = combine(
        repository.sessions, repository.visits, repository.bodyRecords, _lastBackup, backupSnoozed
    ) { sessions, visits, body, last, snoozed ->
        val dates = sessions.map { it.data } + visits.map { it.data } + body.map { it.data }
        needsBackup(dates, last, snoozed, todayIso())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Sharing & Import
    private val shareWorkoutId = MutableStateFlow<String?>(null)

    private val _workoutToShare = MutableStateFlow<Workout?>(null)
    val workoutToShare: StateFlow<Workout?> = _workoutToShare.asStateFlow()

    private val _sharePackage = MutableStateFlow<WorkoutSharePackage?>(null)
    val sharePackage: StateFlow<WorkoutSharePackage?> = _sharePackage.asStateFlow()

    private val _qrCodeBitmap = MutableStateFlow<Bitmap?>(null)
    val qrCodeBitmap: StateFlow<Bitmap?> = _qrCodeBitmap.asStateFlow()

    private val _showQrDialog = MutableStateFlow(false)
    val showQrDialog: StateFlow<Boolean> = _showQrDialog.asStateFlow()

    // Import State
    private val _importCandidate = MutableStateFlow<WorkoutSharePackage?>(null)
    val importCandidate: StateFlow<WorkoutSharePackage?> = _importCandidate.asStateFlow()

    private val _importConflicts = MutableStateFlow<List<FitTreinoRepository.ExerciseConflict>>(emptyList())
    val importConflicts: StateFlow<List<FitTreinoRepository.ExerciseConflict>> = _importConflicts.asStateFlow()

    private val _conflictResolutions = MutableStateFlow<Map<String, ConflictAction>>(emptyMap())
    val conflictResolutions: StateFlow<Map<String, ConflictAction>> = _conflictResolutions.asStateFlow()

    private val _showImportPreview = MutableStateFlow(false)
    val showImportPreview: StateFlow<Boolean> = _showImportPreview.asStateFlow()

    private val _showConflictResolutionDialog = MutableStateFlow(false)
    val showConflictResolutionDialog: StateFlow<Boolean> = _showConflictResolutionDialog.asStateFlow()

    // Settings & Backup Dialog
    private val _showSettingsDialog = MutableStateFlow(false)
    val showSettingsDialog: StateFlow<Boolean> = _showSettingsDialog.asStateFlow()

    init {
        // Mantém o pacote e o QR Code em dia quando o treino escolhido é editado ou excluído
        viewModelScope.launch {
            combine(shareWorkoutId, repository.workouts, repository.exercises) { id, _, _ -> id }
                .collectLatest { id ->
                    val pkg = id?.let { repository.createSharePackage(it) }
                    val bitmap = pkg?.let {
                        withContext(Dispatchers.Default) {
                            QrCodeHelper.generateQrBitmap(QrCodeHelper.linkFor(JsonSerialization.sharePackageToBase64(it)))
                        }
                    }
                    _workoutToShare.value = pkg?.treino
                    _sharePackage.value = pkg
                    _qrCodeBitmap.value = bitmap
                }
        }
    }

    fun setTab(tab: BottomTab) {
        _currentTab.value = tab
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        settings.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun postFeedback(message: String, onUndo: (() -> Unit)? = null) {
        _userFeedback.trySend(Feedback(message, onUndo))
    }

    // --- Search & Filter ---

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setMuscleFilter(filter: MuscleGroup?) {
        _selectedMuscleFilter.value = filter
    }

    // --- Exercise Library Actions ---

    fun openCreateExercise(name: String = "", group: MuscleGroup? = null) {
        _exerciseEditing.value = null
        _newExerciseStart.value = name to group
        _showExerciseEditor.value = true
    }

    fun openEditExercise(exercise: Exercise) {
        _exerciseEditing.value = exercise
        _showExerciseEditor.value = true
    }

    fun dismissExerciseEditor() {
        _showExerciseEditor.value = false
        _exerciseEditing.value = null
    }

    fun saveExercise(exercise: Exercise) {
        viewModelScope.launch {
            val isNew = _exerciseEditing.value == null
            val result = if (isNew) {
                repository.addExercise(exercise)
            } else {
                repository.updateExercise(exercise)
            }
            if (result.isSuccess) {
                _showExerciseEditor.value = false
                _exerciseEditing.value = null
                if (isNew && _showExercisePickerForWorkout.value) {
                    _createdInPicker.value = listOf(exercise.id) + _createdInPicker.value
                    _pickerSelection.value += exercise.id
                    postFeedback("Exercício criado e já marcado.")
                } else {
                    postFeedback("Exercício salvo com sucesso!")
                }
            } else {
                postFeedback(result.exceptionOrNull()?.message ?: "Erro ao salvar exercício.")
            }
        }
    }

    fun initiateDeleteExercise(exercise: Exercise) {
        _exercisePendingDelete.value = exercise
        val affected = repository.getWorkoutsUsingExercise(exercise.id)
        if (affected.isNotEmpty()) {
            _deletionConflictWorkouts.value = affected
        } else {
            _deletionConflictWorkouts.value = emptyList()
        }
    }

    fun cancelDeleteExercise() {
        _exercisePendingDelete.value = null
        _deletionConflictWorkouts.value = emptyList()
    }

    fun confirmDeleteUnusedExercise() {
        val exercise = _exercisePendingDelete.value ?: return
        val result = repository.deleteExercise(exercise.id)
        if (result.isSuccess) {
            postFeedback("Exercício \"${exercise.nome}\" excluído.") { repository.addExercise(exercise) }
        } else {
            postFeedback(result.exceptionOrNull()?.message ?: "Não foi possível excluir o exercício.")
        }
        cancelDeleteExercise()
    }

    fun removeExerciseFromWorkoutsAndProceedDelete() {
        val exercise = _exercisePendingDelete.value ?: return
        repository.removeExerciseFromWorkoutsAndDelete(exercise.id)
        postFeedback("Exercício removido dos treinos e excluído.")
        cancelDeleteExercise()
    }

    fun openReplaceExercise(exercise: Exercise) {
        _exerciseToReplace.value = exercise
    }

    fun dismissReplaceExercise() {
        _exerciseToReplace.value = null
        cancelDeleteExercise()
    }

    fun confirmReplaceExercise(new: Exercise, sameMovement: Boolean, deleteOld: Boolean) {
        val old = _exerciseToReplace.value ?: return
        repository.replaceExercise(old, new, sameMovement, deleteOld)
        postFeedback("\"${old.nome}\" foi substituído por \"${new.nome}\".")
        dismissReplaceExercise()
    }

    // --- Workout Actions ---

    fun openCreateWorkout() {
        _editingWorkout.value = null
        _editorWorkoutName.value = ""
        _editorWorkoutDesc.value = ""
        _editorWorkoutRefs.value = emptyList()
        _showWorkoutEditor.value = true
    }

    fun openEditWorkout(workout: Workout) {
        _editingWorkout.value = workout
        _editorWorkoutName.value = workout.nome
        _editorWorkoutDesc.value = workout.descricao
        _editorWorkoutRefs.value = workout.exercicios
        _showWorkoutEditor.value = true
    }

    fun dismissWorkoutEditor() {
        _showWorkoutEditor.value = false
        _showExercisePickerForWorkout.value = false
        _editingWorkout.value = null
    }

    fun updateEditorName(name: String) {
        _editorWorkoutName.value = name
    }

    fun updateEditorDesc(desc: String) {
        _editorWorkoutDesc.value = desc
    }

    fun openExercisePickerForWorkout() {
        _pickerSelection.value = _editorWorkoutRefs.value.map { it.exercicioId }.toSet()
        _createdInPicker.value = emptyList()
        _showExercisePickerForWorkout.value = true
    }

    fun setPickerSelected(exerciseId: String, selected: Boolean) {
        _pickerSelection.value = if (selected) _pickerSelection.value + exerciseId else _pickerSelection.value - exerciseId
    }

    fun dismissExercisePickerForWorkout() {
        _showExercisePickerForWorkout.value = false
    }

    /** Deixa o treino com exatamente os exercícios marcados, preservando ordem e personalizações. */
    fun setWorkoutExercises(selectedIds: Set<String>) {
        val kept = _editorWorkoutRefs.value.filter { it.exercicioId in selectedIds }
        val keptIds = kept.map { it.exercicioId }.toSet()
        val library = repository.exercises.value.associateBy { it.id }
        val added = selectedIds.filter { it !in keptIds }.mapNotNull { library[it] }.map { WorkoutExerciseRef.forExercise(it) }
        _editorWorkoutRefs.value = kept + added
        _showExercisePickerForWorkout.value = false
    }

    fun removeExerciseFromWorkoutEditor(index: Int) {
        val current = _editorWorkoutRefs.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _editorWorkoutRefs.value = current
        }
    }

    fun moveExerciseInWorkoutEditor(fromIndex: Int, toIndex: Int) {
        val current = _editorWorkoutRefs.value.toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices) {
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            _editorWorkoutRefs.value = current
        }
    }

    fun toggleComboInWorkoutEditor(index: Int) {
        _editorWorkoutRefs.value = _editorWorkoutRefs.value.toggleComboWithNext(index)
    }

    fun updateWorkoutRefOverride(index: Int, updatedRef: WorkoutExerciseRef) {
        val current = _editorWorkoutRefs.value.toMutableList()
        if (index in current.indices) {
            current[index] = updatedRef
            _editorWorkoutRefs.value = current
        }
    }

    fun saveWorkoutFromEditor() {
        val name = _editorWorkoutName.value.trim()
        if (name.isEmpty()) {
            postFeedback("Por favor, digite um nome para o treino.")
            return
        }
        if (_editorWorkoutRefs.value.isEmpty()) {
            postFeedback("Adicione ao menos um exercício ao treino.")
            return
        }

        val workout = Workout(
            id = _editingWorkout.value?.id ?: UUID.randomUUID().toString(),
            nome = name,
            descricao = _editorWorkoutDesc.value.trim(),
            exercicios = _editorWorkoutRefs.value.withCleanCombos()
        )

        val result = if (_editingWorkout.value == null) {
            repository.addWorkout(workout)
        } else {
            repository.updateWorkout(workout)
        }

        if (result.isSuccess) {
            _showWorkoutEditor.value = false
            _editingWorkout.value = null
            postFeedback("Treino salvo com sucesso!")
        } else {
            postFeedback(result.exceptionOrNull()?.message ?: "Erro ao salvar treino.")
        }
    }

    fun initiateDeleteWorkout(workout: Workout) {
        _workoutPendingDelete.value = workout
    }

    fun dismissDeleteWorkout() {
        _workoutPendingDelete.value = null
    }

    fun confirmDeleteWorkout() {
        val workout = _workoutPendingDelete.value ?: return
        val index = repository.workouts.value.indexOfFirst { it.id == workout.id }
        repository.deleteWorkout(workout.id)
        postFeedback("Treino \"${workout.nome}\" excluído.") { repository.restoreWorkout(workout, index) }
        _workoutPendingDelete.value = null
    }

    fun duplicateWorkout(workout: Workout) {
        val copy = repository.duplicateWorkout(workout.id)
        if (copy != null) {
            postFeedback("Treino duplicado com sucesso!")
        }
    }

    // --- Visualização ---

    fun openWorkoutView(workout: Workout) {
        _viewingWorkout.value = workout
    }

    fun closeWorkoutView() {
        _viewingWorkout.value = null
    }

    // --- Treino em andamento e evolução ---

    /** Começa o treino do zero, no lugar de outro que esteja em andamento. */
    fun startWorkout(workout: Workout) {
        repository.setActiveWorkout(ActiveWorkout.from(workout, repository.exercises.value, todayIso(), nowMinutes()))
        _showActiveWorkout.value = true
    }

    fun resumeWorkout() {
        _showActiveWorkout.value = true
    }

    /** Sai da tela; o treino continua em andamento. */
    fun leaveActiveWorkout() {
        _showActiveWorkout.value = false
    }

    fun updateActiveExercise(index: Int, change: (ActiveExercise) -> ActiveExercise) {
        repository.setActiveWorkout(repository.activeWorkout.value?.updateExercise(index, change))
    }

    fun updateActiveNote(text: String) {
        repository.setActiveWorkout(repository.activeWorkout.value?.copy(observacao = text.take(Limits.OBSERVACAO_CHARS)))
    }

    fun discardActiveWorkout() {
        repository.setActiveWorkout(null)
        _showActiveWorkout.value = false
        postFeedback("Treino descartado.")
    }

    fun finishActiveWorkout() {
        if (repository.finishActiveWorkout() == null) return
        _showActiveWorkout.value = false
        // Mostra logo onde o treino ficou guardado
        openProgress()
        postFeedback("Treino concluído e salvo no histórico.")
    }

    fun openProgress() {
        _showProgress.value = true
    }

    fun closeProgress() {
        _showProgress.value = false
    }

    fun deleteSession(sessionId: String) {
        val session = repository.sessions.value.find { it.id == sessionId } ?: return
        repository.deleteSession(sessionId)
        postFeedback("Registro excluído.") { repository.saveSession(session) }
    }

    fun openEditSession(session: WorkoutSession) {
        _sessionDraft.value = SessionDraft.of(session)
    }

    fun updateSessionDraft(change: (SessionDraft) -> SessionDraft) {
        _sessionDraft.value = _sessionDraft.value?.let(change)
    }

    fun dismissSessionEditor() {
        _sessionDraft.value = null
    }

    fun saveSessionDraft() {
        val session = _sessionDraft.value?.toSession() ?: return
        repository.saveSession(session)
        _sessionDraft.value = null
        postFeedback("Registro corrigido.")
    }

    // --- Peso e medidas ---

    fun openBodyEditor(record: BodyRecord? = null) {
        _bodyEditing.value = record
        _showBodyEditor.value = true
    }

    fun dismissBodyEditor() {
        _showBodyEditor.value = false
        _bodyEditing.value = null
    }

    fun saveBodyRecord(record: BodyRecord) {
        repository.saveBodyRecord(record)
        dismissBodyEditor()
        postFeedback("Medidas salvas.")
    }

    fun deleteBodyRecord(record: BodyRecord) {
        repository.deleteBodyRecord(record.id)
        postFeedback("Medidas excluídas.") { repository.saveBodyRecord(record) }
    }

    // --- Visitas ---

    fun setVisitFilter(filter: VisitFilter) {
        val de = filter.de
        val ate = filter.ate
        // Datas trocadas: o período continua valendo, na ordem certa
        _visitFilter.value = if (de != null && ate != null && de > ate) filter.copy(de = ate, ate = de) else filter
    }

    fun openCreateVisit() {
        _visitEditing.value = null
        _showVisitEditor.value = true
    }

    fun openEditVisit(visit: Visit) {
        _visitEditing.value = visit
        _showVisitEditor.value = true
    }

    fun dismissVisitEditor() {
        _showVisitEditor.value = false
        _visitEditing.value = null
    }

    fun saveVisit(visit: Visit) {
        repository.saveVisit(visit)
        dismissVisitEditor()
        // Um filtro ativo pode esconder a visita recém-salva; sem aviso, pareceria que ela se perdeu
        postFeedback(if (_visitFilter.value.matches(visit)) "Visita salva." else "Visita salva, mas fora do filtro atual.")
    }

    fun deleteVisit(visit: Visit) {
        repository.deleteVisit(visit.id)
        postFeedback("Visita excluída.") { repository.saveVisit(visit) }
    }

    /** Abre como visita o treino que um aluno fez e enviou, para conferir, avaliar e salvar. */
    private fun receiveSession(session: WorkoutSession) {
        val saved = repository.visits.value.find { it.treino?.id == session.id }
        _visitEditing.value = saved ?: Visit(data = session.data, inicio = session.inicio, treino = session)
        _currentTab.value = BottomTab.VISITAS
        _showVisitEditor.value = true
        if (saved != null) postFeedback("Este treino já tinha sido importado.")
    }

    private fun receiveEvaluation(evaluation: WorkoutEvaluation) {
        if (repository.saveEvaluation(evaluation)) {
            openProgress()
            postFeedback("Avaliação guardada no treino.")
        } else {
            postFeedback("O treino desta avaliação não está no histórico deste celular.")
        }
    }

    // --- Sharing & Package Creation ---

    fun prepareShareWorkout(workout: Workout) {
        shareWorkoutId.value = workout.id
    }

    fun openQrCodeDialog() {
        _showQrDialog.value = true
    }

    fun dismissQrCodeDialog() {
        _showQrDialog.value = false
    }

    // --- Import Flow ---

    /** Reconhece sozinho o que chegou: treino para montar, treino feito por um aluno ou avaliação do personal. */
    fun analyzeImportPayload(rawInput: String) {
        if (rawInput.isBlank()) {
            postFeedback("Cole a mensagem ou o código recebido.")
            return
        }
        val result = JsonSerialization.parseSharePackage(rawInput)
        if (result.isFailure) {
            JsonSerialization.parseSession(rawInput).getOrNull()?.let { return receiveSession(it) }
            JsonSerialization.parseEvaluation(rawInput).getOrNull()?.let { return receiveEvaluation(it) }
            postFeedback("Código inválido ou incompleto. Copie a mensagem inteira.")
            return
        }

        val pkg = result.getOrThrow()
        _importCandidate.value = pkg

        val conflicts = repository.detectConflicts(pkg)
        _importConflicts.value = conflicts

        val initialResolutions = mutableMapOf<String, ConflictAction>()
        conflicts.forEach { conflict ->
            initialResolutions[conflict.incoming.id] = ConflictAction.USE_EXISTING
        }
        _conflictResolutions.value = initialResolutions

        _showImportPreview.value = true
    }

    /** Link de um QR Code lido pela câmera do celular. */
    fun openReceivedLink(link: String) {
        // Abrir por cima de uma edição perderia o que ainda não foi salvo
        if (_showWorkoutEditor.value || _showExerciseEditor.value || _showVisitEditor.value ||
            _showBodyEditor.value || _sessionDraft.value != null
        ) {
            postFeedback("Salve ou feche a edição e leia o QR Code de novo.")
            return
        }
        dismissReplaceExercise()
        _viewingWorkout.value = null
        _showActiveWorkout.value = false
        _showProgress.value = false
        _showSettingsDialog.value = false
        _showQrDialog.value = false
        _currentTab.value = BottomTab.COMPARTILHAR
        analyzeImportPayload(link)
    }

    /** Foto ou imagem com o QR Code de um treino. */
    fun importQrImage(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    QrCodeHelper.readQrCode { resolver.openInputStream(uri) }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            if (text != null) {
                analyzeImportPayload(text)
            } else {
                postFeedback("Não encontrei o QR Code. Fotografe de perto, com ele inteiro e sem reflexo.")
            }
        }
    }

    fun dismissImportPreview() {
        _showImportPreview.value = false
        _importCandidate.value = null
        _importConflicts.value = emptyList()
    }

    fun openConflictResolutionDialog() {
        _showConflictResolutionDialog.value = true
    }

    fun dismissConflictResolutionDialog() {
        _showConflictResolutionDialog.value = false
    }

    fun setConflictResolution(incomingExerciseId: String, action: ConflictAction) {
        val map = _conflictResolutions.value.toMutableMap()
        map[incomingExerciseId] = action
        _conflictResolutions.value = map
    }

    fun confirmImport() {
        val pkg = _importCandidate.value ?: return
        val imported = repository.importSharePackage(pkg, _conflictResolutions.value)
        _showImportPreview.value = false
        _showConflictResolutionDialog.value = false
        _importCandidate.value = null
        _importConflicts.value = emptyList()
        postFeedback("Treino \"${imported.nome}\" importado com sucesso!")
        _currentTab.value = BottomTab.TREINOS
    }

    // --- Full Backup ---

    fun openSettings() {
        _showSettingsDialog.value = true
    }

    fun dismissSettings() {
        _showSettingsDialog.value = false
    }

    fun importFullBackupJson(json: String, replaceAll: Boolean) {
        // Fecha o diálogo nos dois casos: o aviso apareceria atrás dele
        _showSettingsDialog.value = false
        JsonSerialization.parseFullBackup(json)
            .onSuccess {
                repository.importFullBackup(it, replaceAll)
                postFeedback("Backup importado com sucesso!")
            }
            .onFailure { postFeedback(it.message ?: "Erro ao importar backup.") }
    }

    // --- Arquivos (sempre fora da thread principal) ---

    fun importBackupFile(uri: Uri) = readFile(uri) { importFullBackupJson(it, replaceAll = false) }

    fun importWorkoutFile(uri: Uri) {
        if (resolver.getType(uri)?.startsWith("image/") == true) {
            importQrImage(uri)
        } else {
            readFile(uri) { analyzeImportPayload(it) }
        }
    }

    fun exportBackupFile(uri: Uri) {
        _showSettingsDialog.value = false
        writeFile(uri, JsonSerialization.fullBackupToJson(repository.exportFullBackup())) {
            _lastBackup.value = todayIso()
            settings.edit().putString(KEY_LAST_BACKUP, _lastBackup.value).apply()
        }
    }

    fun snoozeBackupReminder() {
        backupSnoozed.value = todayIso()
        settings.edit().putString(KEY_BACKUP_SNOOZED, backupSnoozed.value).apply()
    }

    private fun readFile(uri: Uri, onRead: (String) -> Unit) {
        viewModelScope.launch {
            val text = try {
                withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { it.readTextLimited() }
                }
            } catch (e: IOException) {
                null
            } catch (e: SecurityException) {
                null
            }
            if (text == null) {
                _showSettingsDialog.value = false
                postFeedback("Não foi possível ler o arquivo.")
            } else {
                onRead(text)
            }
        }
    }

    private fun writeFile(uri: Uri, content: String, onSaved: () -> Unit) {
        viewModelScope.launch {
            val saved = try {
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) } != null
                }
            } catch (e: IOException) {
                false
            } catch (e: SecurityException) {
                false
            }
            if (saved) onSaved()
            postFeedback(if (saved) "Arquivo salvo." else "Não foi possível salvar o arquivo.")
        }
    }

    private val resolver get() = getApplication<Application>().contentResolver

    fun resetToDefaults() {
        repository.resetToDefaults()
        postFeedback("Biblioteca restaurada para os exercícios padrão.")
        _showSettingsDialog.value = false
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_LAST_BACKUP = "last_backup"
        const val KEY_BACKUP_SNOOZED = "backup_snoozed"
    }
}
