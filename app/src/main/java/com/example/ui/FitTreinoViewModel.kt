package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConflictAction
import com.example.data.FitTreinoRepository
import com.example.data.JsonSerialization
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSharePackage
import com.example.ui.theme.ThemeMode
import com.example.util.QrCodeHelper
import com.example.util.VibrationHelper
import com.example.util.readTextLimited
import com.example.util.seriesFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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
import java.io.IOException
import java.util.UUID

enum class BottomTab(val title: String) {
    EXERCICIOS("Exercícios"),
    TREINOS("Treinos"),
    COMPARTILHAR("Compartilhar")
}

data class ActiveWorkoutSession(
    val workout: Workout,
    val currentExerciseIndex: Int = 0,
    val completedSets: Map<String, Boolean> = emptyMap(), // key: "$exerciseIndex-$setIndex"
    val startTimeMillis: Long = System.currentTimeMillis()
)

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
    private val _userFeedback = Channel<String>(Channel.BUFFERED)
    val userFeedback: Flow<String> = _userFeedback.receiveAsFlow()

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
        list.filter { exercise ->
            val matchesFilter = filter == null || exercise.grupoMuscular == filter
            val matchesQuery = query.isBlank() || 
                exercise.nome.contains(query, ignoreCase = true) ||
                exercise.grupoMuscular.displayName.contains(query, ignoreCase = true) ||
                exercise.observacoes.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.exercises.value)

    // Exercise Dialogs State
    private val _showExerciseEditor = MutableStateFlow(false)
    val showExerciseEditor: StateFlow<Boolean> = _showExerciseEditor.asStateFlow()

    private val _exerciseEditing = MutableStateFlow<Exercise?>(null)
    val exerciseEditing: StateFlow<Exercise?> = _exerciseEditing.asStateFlow()

    // Exercise Deletion Conflict
    private val _exercisePendingDelete = MutableStateFlow<Exercise?>(null)
    val exercisePendingDelete: StateFlow<Exercise?> = _exercisePendingDelete.asStateFlow()

    private val _deletionConflictWorkouts = MutableStateFlow<List<Workout>>(emptyList())
    val deletionConflictWorkouts: StateFlow<List<Workout>> = _deletionConflictWorkouts.asStateFlow()

    private val _showReplaceExercisePicker = MutableStateFlow(false)
    val showReplaceExercisePicker: StateFlow<Boolean> = _showReplaceExercisePicker.asStateFlow()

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

    // Workout Deletion Dialog
    private val _workoutPendingDelete = MutableStateFlow<Workout?>(null)
    val workoutPendingDelete: StateFlow<Workout?> = _workoutPendingDelete.asStateFlow()

    // Active Workout Player ("Executar Treino")
    private val _activeSession = MutableStateFlow<ActiveWorkoutSession?>(null)
    val activeSession: StateFlow<ActiveWorkoutSession?> = _activeSession.asStateFlow()

    // Rest Countdown Timer
    private val _restSecondsTotal = MutableStateFlow(60)
    val restSecondsTotal: StateFlow<Int> = _restSecondsTotal.asStateFlow()

    private val _restSecondsRemaining = MutableStateFlow(0)
    val restSecondsRemaining: StateFlow<Int> = _restSecondsRemaining.asStateFlow()

    private val _isRestTimerActive = MutableStateFlow(false)
    val isRestTimerActive: StateFlow<Boolean> = _isRestTimerActive.asStateFlow()

    private var restTimerJob: Job? = null
    private var restEndsAt = 0L // SystemClock.elapsedRealtime()

    // Workout Finished Modal
    private val _workoutFinishedSummary = MutableStateFlow<WorkoutSummary?>(null)
    val workoutFinishedSummary: StateFlow<WorkoutSummary?> = _workoutFinishedSummary.asStateFlow()

    data class WorkoutSummary(
        val workoutName: String,
        val durationMinutes: Int,
        val completedSetsCount: Int,
        val totalSetsCount: Int
    )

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
                            QrCodeHelper.generateQrBitmap(JsonSerialization.sharePackageToBase64(it))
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

    fun postFeedback(message: String) {
        _userFeedback.trySend(message)
    }

    // --- Search & Filter ---

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setMuscleFilter(filter: MuscleGroup?) {
        _selectedMuscleFilter.value = filter
    }

    // --- Exercise Library Actions ---

    fun openCreateExercise() {
        _exerciseEditing.value = null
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
            val result = if (_exerciseEditing.value == null) {
                repository.addExercise(exercise)
            } else {
                repository.updateExercise(exercise)
            }
            if (result.isSuccess) {
                _showExerciseEditor.value = false
                _exerciseEditing.value = null
                postFeedback("Exercício salvo com sucesso!")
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
        _showReplaceExercisePicker.value = false
    }

    fun confirmDeleteUnusedExercise() {
        val exercise = _exercisePendingDelete.value ?: return
        val result = repository.deleteExercise(exercise.id)
        if (result.isSuccess) {
            postFeedback("Exercício \"${exercise.nome}\" excluído.")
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

    fun openReplaceExercisePicker() {
        _showReplaceExercisePicker.value = true
    }

    fun confirmReplaceAndProceedDelete(newExerciseId: String) {
        val oldExercise = _exercisePendingDelete.value ?: return
        val newExercise = repository.exercises.value.find { it.id == newExerciseId }
        repository.replaceExerciseInWorkouts(oldExercise.id, newExerciseId)
        postFeedback("Exercício substituído por \"${newExercise?.nome ?: ""}\" nos treinos e excluído.")
        cancelDeleteExercise()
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
        _showExercisePickerForWorkout.value = true
    }

    fun dismissExercisePickerForWorkout() {
        _showExercisePickerForWorkout.value = false
    }

    /** Deixa o treino com exatamente os exercícios marcados, preservando ordem e personalizações. */
    fun setWorkoutExercises(selectedIds: Set<String>) {
        val kept = _editorWorkoutRefs.value.filter { it.exercicioId in selectedIds }
        val keptIds = kept.map { it.exercicioId }.toSet()
        val added = selectedIds.filter { it !in keptIds }.map { WorkoutExerciseRef(exercicioId = it) }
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
            exercicios = _editorWorkoutRefs.value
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
        repository.deleteWorkout(workout.id)
        postFeedback("Treino \"${workout.nome}\" excluído.")
        _workoutPendingDelete.value = null
    }

    fun duplicateWorkout(workout: Workout) {
        val copy = repository.duplicateWorkout(workout.id)
        if (copy != null) {
            postFeedback("Treino duplicado com sucesso!")
        }
    }

    // --- Active Workout Player ("Executar Treino") ---

    fun startWorkoutSession(workout: Workout) {
        if (workout.exercicios.isEmpty()) {
            postFeedback("Este treino não possui exercícios cadastrados.")
            return
        }
        _activeSession.value = ActiveWorkoutSession(workout = workout)
        _workoutFinishedSummary.value = null
        stopRestTimer()
    }

    fun endWorkoutSession() {
        _activeSession.value = null
        stopRestTimer()
        _workoutFinishedSummary.value = null
    }

    fun nextExercise() {
        val session = _activeSession.value ?: return
        if (session.currentExerciseIndex < session.workout.exercicios.size - 1) {
            _activeSession.value = session.copy(currentExerciseIndex = session.currentExerciseIndex + 1)
        }
    }

    fun prevExercise() {
        val session = _activeSession.value ?: return
        if (session.currentExerciseIndex > 0) {
            _activeSession.value = session.copy(currentExerciseIndex = session.currentExerciseIndex - 1)
        }
    }

    fun toggleSetCompleted(exerciseIndex: Int, setIndex: Int, restSeconds: Int) {
        val session = _activeSession.value ?: return
        val key = "$exerciseIndex-$setIndex"
        val currentDone = session.completedSets[key] == true
        val newDone = !currentDone
        val updatedMap = session.completedSets.toMutableMap()
        updatedMap[key] = newDone
        _activeSession.value = session.copy(completedSets = updatedMap)

        VibrationHelper.vibrateClick(getApplication())

        if (newDone && restSeconds > 0) {
            startRestTimer(restSeconds)
        }
    }

    fun startRestTimer(seconds: Int) {
        if (seconds <= 0) return
        _restSecondsTotal.value = seconds
        _restSecondsRemaining.value = seconds
        runRestTimer()
    }

    // Conta a partir do horário de término: atrasos do sistema não acumulam e o valor nunca fica negativo.
    private fun runRestTimer() {
        restTimerJob?.cancel()
        restEndsAt = SystemClock.elapsedRealtime() + _restSecondsRemaining.value * 1000L
        _isRestTimerActive.value = true
        restTimerJob = viewModelScope.launch {
            while (true) {
                val left = restEndsAt - SystemClock.elapsedRealtime()
                if (left <= 0) break
                _restSecondsRemaining.value = ((left + 999) / 1000).toInt()
                delay((left - 1) % 1000 + 1)
            }
            _restSecondsRemaining.value = 0
            _isRestTimerActive.value = false
            VibrationHelper.vibrateRestFinished(getApplication())
            postFeedback("Descanso encerrado. Próxima série!")
        }
    }

    fun pauseRestTimer() {
        restTimerJob?.cancel()
        _isRestTimerActive.value = false
    }

    fun resumeRestTimer() {
        if (_restSecondsRemaining.value > 0 && !_isRestTimerActive.value) runRestTimer()
    }

    fun addRestTime(secondsToAdd: Int) {
        val newTime = _restSecondsRemaining.value + secondsToAdd
        if (newTime <= 0) {
            stopRestTimer()
            return
        }
        _restSecondsRemaining.value = newTime
        _restSecondsTotal.value = maxOf(_restSecondsTotal.value, newTime)
        if (_isRestTimerActive.value) runRestTimer()
    }

    fun skipRestTimer() {
        stopRestTimer()
    }

    private fun stopRestTimer() {
        restTimerJob?.cancel()
        restTimerJob = null
        _isRestTimerActive.value = false
        _restSecondsRemaining.value = 0
    }

    fun finishWorkout() {
        val session = _activeSession.value ?: return
        val elapsedMillis = System.currentTimeMillis() - session.startTimeMillis
        val durationMins = (elapsedMillis / 60000).toInt().coerceAtLeast(1)

        val exerciseMap = repository.exercises.value.associateBy { it.id }
        val totalSets = session.workout.exercicios.sumOf { it.seriesFor(exerciseMap[it.exercicioId]) }
        val completedCount = session.completedSets.values.count { it }

        _workoutFinishedSummary.value = WorkoutSummary(
            workoutName = session.workout.nome,
            durationMinutes = durationMins,
            completedSetsCount = completedCount,
            totalSetsCount = totalSets
        )
        stopRestTimer()
    }

    /** Volta ao treino quando ele foi finalizado antes da hora. */
    fun resumeWorkoutSession() {
        _workoutFinishedSummary.value = null
    }

    fun dismissWorkoutFinished() {
        _workoutFinishedSummary.value = null
        _activeSession.value = null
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

    fun analyzeImportPayload(rawInput: String) {
        if (rawInput.isBlank()) {
            postFeedback("Insira ou cole o código do treino.")
            return
        }
        val result = JsonSerialization.parseSharePackage(rawInput)
        if (result.isFailure) {
            postFeedback("Código de treino inválido ou corrompido.")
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

    fun importWorkoutFile(uri: Uri) = readFile(uri) { analyzeImportPayload(it) }

    fun exportBackupFile(uri: Uri) {
        _showSettingsDialog.value = false
        writeFile(uri, JsonSerialization.fullBackupToJson(repository.exportFullBackup()))
    }

    fun exportWorkoutFile(uri: Uri) {
        val pkg = _sharePackage.value ?: return
        writeFile(uri, JsonSerialization.sharePackageToJson(pkg))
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

    private fun writeFile(uri: Uri, content: String) {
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
    }
}
