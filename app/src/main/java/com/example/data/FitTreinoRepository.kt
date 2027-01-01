package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ActiveWorkout
import com.example.model.BodyRecord
import com.example.model.Exercise
import com.example.model.ExerciseLog
import com.example.model.FullBackupPackage
import com.example.model.LoadUnit
import com.example.model.Visit
import com.example.model.Workout
import com.example.model.WorkoutEvaluation
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSession
import com.example.model.WorkoutSharePackage
import com.example.util.normalizedForSearch
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class ConflictAction {
    USE_EXISTING,   // Use local exercise, point workout ref to existing ID
    CREATE_COPY,    // Import as new exercise with "(Importado)" suffix and new ID
    REPLACE_EXISTING // Overwrite local exercise attributes with imported ones
}

class FitTreinoRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("fittreino_storage", Context.MODE_PRIVATE)

    private val _exercises = MutableStateFlow<List<Exercise>>(emptyList())
    val exercises: StateFlow<List<Exercise>> = _exercises.asStateFlow()

    private val _workouts = MutableStateFlow<List<Workout>>(emptyList())
    val workouts: StateFlow<List<Workout>> = _workouts.asStateFlow()

    /** Da mais recente para a mais antiga. */
    private val _visits = MutableStateFlow<List<Visit>>(emptyList())
    val visits: StateFlow<List<Visit>> = _visits.asStateFlow()

    /** Treinos concluídos. */
    private val _sessions = MutableStateFlow<List<WorkoutSession>>(emptyList())
    val sessions: StateFlow<List<WorkoutSession>> = _sessions.asStateFlow()

    /** Peso e medidas do corpo, do mais recente para o mais antigo. */
    private val _bodyRecords = MutableStateFlow<List<BodyRecord>>(emptyList())
    val bodyRecords: StateFlow<List<BodyRecord>> = _bodyRecords.asStateFlow()

    /** Gravado a cada alteração: o Android pode encerrar o app no meio do treino. */
    private val _activeWorkout = MutableStateFlow<ActiveWorkout?>(null)
    val activeWorkout: StateFlow<ActiveWorkout?> = _activeWorkout.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        val savedExercises = try {
            JsonSerialization.indexById(JSONArray(prefs.getString(KEY_EXERCISES, null) ?: "[]"))
        } catch (_: JSONException) {
            emptyMap()
        }

        _exercises.value = loadList(KEY_EXERCISES) { JsonSerialization.exerciseFromJson(it) }?.distinctBy { it.id }
            ?: InitialData.getDefaultExercises().also(::saveExercisesToPrefs)
        addNewCatalogExercises()
        _workouts.value = loadList(KEY_WORKOUTS) { JsonSerialization.workoutFromJson(it, savedExercises) }?.distinctBy { it.id }
            ?: InitialData.getDefaultWorkouts().also(::saveWorkoutsToPrefs)

        _visits.value = loadList(KEY_VISITS) { JsonSerialization.visitFromJson(it) }.orEmpty().distinctBy { it.id }.newestFirst()

        _sessions.value = loadList(KEY_SESSIONS) { JsonSerialization.sessionFromJson(it) }.orEmpty().distinctBy { it.id }
        _bodyRecords.value = loadList(KEY_BODY) { JsonSerialization.bodyRecordFromJson(it) }.orEmpty()
            .distinctBy { it.id }
            .sortedByDescending { it.data }
        _activeWorkout.value = prefs.getString(KEY_ACTIVE_WORKOUT, null)
            ?.let { runCatching { JsonSerialization.activeWorkoutFromJson(JSONObject(it)) }.getOrNull() }

        // Séries, repetições, carga e intervalo saíram do exercício e foram para o treino. Os dois lados
        // são gravados juntos: salvar só o exercício apagaria valores de que o treino antigo ainda depende.
        if (savedExercises.values.any(JsonSerialization::isLegacyExercise)) {
            prefs.edit()
                .putString(KEY_EXERCISES, exercisesToJson(_exercises.value))
                .putString(KEY_WORKOUTS, workoutsToJson(_workouts.value))
                .apply()
        }
    }

    /**
     * Leva os exercícios novos do catálogo a quem já tinha o app, uma única vez: o que a pessoa
     * excluir depois não volta, e nomes que ela já cadastrou não são duplicados.
     */
    private fun addNewCatalogExercises() {
        val received = prefs.getInt(KEY_CATALOG_VERSION, 0)
        if (received >= ExerciseCatalog.VERSION) return
        val ids = _exercises.value.map { it.id }.toSet()
        val names = _exercises.value.map { it.nome.normalizedForSearch() }.toSet()
        val added = ExerciseCatalog.addedAfter(received).filter { it.id !in ids && it.nome.normalizedForSearch() !in names }
        if (added.isNotEmpty()) {
            _exercises.value += added
            // O formato antigo ainda não migrado é gravado junto com os treinos, em loadData
            val saved = runCatching { JSONArray(prefs.getString(KEY_EXERCISES, null) ?: "[]") }.getOrDefault(JSONArray())
            if (JsonSerialization.indexById(saved).values.none(JsonSerialization::isLegacyExercise)) {
                saveExercisesToPrefs(_exercises.value)
            }
        }
        prefs.edit().putInt(KEY_CATALOG_VERSION, ExerciseCatalog.VERSION).apply()
    }

    /**
     * Lê uma lista salva, ou null se não há nada aproveitável. Um item ilegível é ignorado sem
     * descartar os demais, e o texto original fica guardado para não perder dados do usuário.
     */
    private fun <T> loadList(key: String, parse: (JSONObject) -> T): List<T>? {
        val raw = prefs.getString(key, null)
        if (raw.isNullOrBlank()) return null

        val array = try {
            JSONArray(raw)
        } catch (_: JSONException) {
            null
        }
        val items = array?.let {
            (0 until it.length()).mapNotNull { i -> runCatching { parse(it.getJSONObject(i)) }.getOrNull() }
        }
        if (array == null || items == null || items.size < array.length()) {
            prefs.edit().putString(key + SUFFIX_CORRUPTED, raw).apply()
        }
        return items?.takeIf { it.isNotEmpty() || array?.length() == 0 }
    }

    private fun exercisesToJson(list: List<Exercise>): String =
        JSONArray(list.map(JsonSerialization::exerciseToJson)).toString()

    private fun workoutsToJson(list: List<Workout>): String =
        JSONArray(list.map(JsonSerialization::workoutToJson)).toString()

    private fun saveExercisesToPrefs(list: List<Exercise>) {
        prefs.edit().putString(KEY_EXERCISES, exercisesToJson(list)).apply()
    }

    private fun saveWorkoutsToPrefs(list: List<Workout>) {
        prefs.edit().putString(KEY_WORKOUTS, workoutsToJson(list)).apply()
    }

    // --- Exercises Operations ---

    fun isExerciseNameDuplicate(name: String, excludeId: String? = null): Boolean {
        val trimmed = name.trim()
        return _exercises.value.any { 
            it.id != excludeId && it.nome.trim().equals(trimmed, ignoreCase = true) 
        }
    }

    fun addExercise(exercise: Exercise): Result<Unit> {
        val trimmedName = exercise.nome.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome do exercício é obrigatório."))
        }
        if (isExerciseNameDuplicate(trimmedName)) {
            return Result.failure(IllegalArgumentException("Já existe um exercício com este nome: \"$trimmedName\"."))
        }

        val updated = _exercises.value + exercise.copy(nome = trimmedName)
        _exercises.value = updated
        saveExercisesToPrefs(updated)
        return Result.success(Unit)
    }

    fun updateExercise(exercise: Exercise): Result<Unit> {
        val trimmedName = exercise.nome.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome do exercício é obrigatório."))
        }
        if (isExerciseNameDuplicate(trimmedName, excludeId = exercise.id)) {
            return Result.failure(IllegalArgumentException("Já existe outro exercício com o nome \"$trimmedName\"."))
        }

        val updated = _exercises.value.map {
            if (it.id == exercise.id) exercise.copy(nome = trimmedName) else it
        }
        _exercises.value = updated
        saveExercisesToPrefs(updated)
        return Result.success(Unit)
    }

    fun getWorkoutsUsingExercise(exerciseId: String): List<Workout> {
        return _workouts.value.filter { workout ->
            workout.exercicios.any { it.exercicioId == exerciseId }
        }
    }

    fun deleteExercise(exerciseId: String): Result<Unit> {
        val affected = getWorkoutsUsingExercise(exerciseId)
        if (affected.isNotEmpty()) {
            return Result.failure(IllegalStateException("Exercício vinculado a ${affected.size} treino(s)."))
        }

        val updated = _exercises.value.filter { it.id != exerciseId }
        _exercises.value = updated
        saveExercisesToPrefs(updated)
        return Result.success(Unit)
    }

    /** Possíveis substitutos: a biblioteca da pessoa e o que vem com o app, mesmo que ela não tenha ou tenha excluído. */
    fun replacementsFor(exercise: Exercise): List<Exercise> {
        val own = _exercises.value.filter { it.id != exercise.id }
        val ids = own.map { it.id }.toSet() + exercise.id
        val names = own.map { it.nome.normalizedForSearch() }.toSet()
        return own + InitialData.getDefaultExercises().filter { it.id !in ids && it.nome.normalizedForSearch() !in names }
    }

    fun usageOf(exercise: Exercise) = ExerciseUsage(
        workouts = getWorkoutsUsingExercise(exercise.id).size,
        sessions = _sessions.value.count { session -> session.exercicios.any { it.exercicioId == exercise.id } },
        visits = _visits.value.count { visit -> visit.treino?.exercicios.orEmpty().any { it.isSameAs(exercise) } }
    )

    data class ExerciseUsage(val workouts: Int, val sessions: Int, val visits: Int)

    /** Nos treinos recebidos de alunos, um exercício criado tem outro ID; o nome é o que coincide. */
    private fun ExerciseLog.isSameAs(exercise: Exercise) =
        exercicioId == exercise.id || nome.normalizedForSearch() == exercise.nome.normalizedForSearch()

    /**
     * Põe [new] no lugar de [old] em todos os treinos, mantendo séries, repetições e intervalo. Com
     * [sameMovement], o peso, o histórico e os treinos recebidos em Visitas também passam para [new].
     */
    fun replaceExercise(old: Exercise, new: Exercise, sameMovement: Boolean, deleteOld: Boolean) {
        val library = _exercises.value.filter { !deleteOld || it.id != old.id }
        _exercises.value = if (library.any { it.id == new.id }) library else library + new
        saveExercisesToPrefs(_exercises.value)

        _workouts.value = _workouts.value.map { workout ->
            // Onde o substituto já está, repeti-lo criaria duas linhas iguais
            val alreadyThere = workout.exercicios.any { it.exercicioId == new.id }
            workout.copy(
                exercicios = workout.exercicios.mapNotNull { ref ->
                    when {
                        ref.exercicioId != old.id -> ref
                        alreadyThere -> null
                        sameMovement -> ref.copy(
                            exercicioId = new.id,
                            // Cópia da explicação antiga esconderia a nova
                            observacoes = ref.observacoes?.takeIf { it.trim() != old.observacoes.trim() }
                        )
                        else -> {
                            val fresh = WorkoutExerciseRef.forExercise(new)
                            // De musculação para cardio, ou o contrário, séries e repetições também perdem o sentido
                            if (fresh.unidade.cardio != ref.unidade.cardio) {
                                fresh.copy(combo = ref.combo)
                            } else {
                                ref.copy(exercicioId = new.id, carga = null, observacoes = null, unidade = fresh.unidade)
                            }
                        }
                    }
                }
            )
        }
        saveWorkoutsToPrefs(_workouts.value)
        if (!sameMovement) return

        fun WorkoutSession.renamed(matches: (ExerciseLog) -> Boolean) =
            copy(exercicios = exercicios.map { if (matches(it)) it.copy(exercicioId = new.id, nome = new.nome) else it })
        setSessions(_sessions.value.map { session -> session.renamed { it.exercicioId == old.id } })
        setVisits(_visits.value.map { visit -> visit.copy(treino = visit.treino?.renamed { it.isSameAs(old) }) })
        _activeWorkout.value?.let { active ->
            setActiveWorkout(
                active.copy(
                    exercicios = active.exercicios.map {
                        if (it.exercicioId == old.id) it.copy(exercicioId = new.id, nome = new.nome) else it
                    }
                )
            )
        }
    }

    fun removeExerciseFromWorkoutsAndDelete(exerciseId: String) {
        val updatedWorkouts = _workouts.value.map { workout ->
            val updatedRefs = workout.exercicios.filter { it.exercicioId != exerciseId }
            workout.copy(exercicios = updatedRefs)
        }
        _workouts.value = updatedWorkouts
        saveWorkoutsToPrefs(updatedWorkouts)

        val updatedExercises = _exercises.value.filter { it.id != exerciseId }
        _exercises.value = updatedExercises
        saveExercisesToPrefs(updatedExercises)
    }

    // --- Workouts Operations ---

    fun addWorkout(workout: Workout): Result<Unit> {
        val trimmed = workout.nome.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome do treino é obrigatório."))
        }
        val cleanWorkout = workout.copy(nome = trimmed)
        val updated = _workouts.value + cleanWorkout
        _workouts.value = updated
        saveWorkoutsToPrefs(updated)
        return Result.success(Unit)
    }

    fun updateWorkout(workout: Workout): Result<Unit> {
        val trimmed = workout.nome.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("O nome do treino é obrigatório."))
        }
        val cleanWorkout = workout.copy(nome = trimmed)
        val updated = _workouts.value.map {
            if (it.id == workout.id) cleanWorkout else it
        }
        _workouts.value = updated
        saveWorkoutsToPrefs(updated)
        return Result.success(Unit)
    }

    fun duplicateWorkout(workoutId: String): Workout? {
        val original = _workouts.value.find { it.id == workoutId } ?: return null
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            nome = "${original.nome} (Cópia)"
        )
        val updated = _workouts.value + copy
        _workouts.value = updated
        saveWorkoutsToPrefs(updated)
        return copy
    }

    /** Desfaz a exclusão, no mesmo lugar da lista. */
    fun restoreWorkout(workout: Workout, index: Int) {
        if (_workouts.value.any { it.id == workout.id }) return
        val updated = _workouts.value.toMutableList().apply { add(index.coerceIn(0, size), workout) }
        _workouts.value = updated
        saveWorkoutsToPrefs(updated)
    }

    fun deleteWorkout(workoutId: String) {
        val updated = _workouts.value.filter { it.id != workoutId }
        _workouts.value = updated
        saveWorkoutsToPrefs(updated)
    }

    // --- Treino em andamento e registros ---

    fun setActiveWorkout(active: ActiveWorkout?) {
        _activeWorkout.value = active
        prefs.edit()
            .putString(KEY_ACTIVE_WORKOUT, active?.let { JsonSerialization.activeWorkoutToJson(it).toString() })
            .apply()
    }

    /** Registra o que foi feito e leva a última série de cada exercício para o treino. */
    fun finishActiveWorkout(): WorkoutSession? {
        val active = _activeWorkout.value ?: return null
        val logs = active.logs()
        if (logs.isEmpty()) return null
        val session = WorkoutSession(
            treinoId = active.treinoId,
            treinoNome = active.treinoNome,
            data = active.data,
            inicio = active.inicio,
            exercicios = logs,
            observacao = active.observacao.trim()
        )
        setSessions(_sessions.value + session)
        _workouts.value.find { it.id == active.treinoId }?.let { updateWorkout(active.nextPlan(it)) }
        setActiveWorkout(null)
        return session
    }

    fun deleteSession(sessionId: String) = setSessions(_sessions.value.filter { it.id != sessionId })

    /** Inclui o registro ou corrige o que tem o mesmo ID. */
    fun saveSession(session: WorkoutSession) = setSessions(_sessions.value.filter { it.id != session.id } + session)

    /** Guarda a resposta do personal no treino a que ela se refere; false se ele não está neste celular. */
    fun saveEvaluation(evaluation: WorkoutEvaluation): Boolean {
        if (_sessions.value.none { it.id == evaluation.registroId }) return false
        setSessions(_sessions.value.map { if (it.id == evaluation.registroId) it.copy(avaliacao = evaluation.texto) else it })
        return true
    }

    private fun setSessions(list: List<WorkoutSession>) {
        _sessions.value = list
        prefs.edit()
            .putString(KEY_SESSIONS, JSONArray(list.map(JsonSerialization::sessionToJson)).toString())
            .apply()
    }

    // --- Peso e medidas ---

    fun saveBodyRecord(record: BodyRecord) = setBodyRecords(_bodyRecords.value.filter { it.id != record.id } + record)

    fun deleteBodyRecord(recordId: String) = setBodyRecords(_bodyRecords.value.filter { it.id != recordId })

    private fun setBodyRecords(list: List<BodyRecord>) {
        val sorted = list.sortedByDescending { it.data }
        _bodyRecords.value = sorted
        prefs.edit()
            .putString(KEY_BODY, JSONArray(sorted.map(JsonSerialization::bodyRecordToJson)).toString())
            .apply()
    }

    // --- Visitas ---

    /** Inclui a visita ou atualiza a que tem o mesmo ID. */
    fun saveVisit(visit: Visit) = setVisits(_visits.value.filter { it.id != visit.id } + visit)

    fun deleteVisit(visitId: String) = setVisits(_visits.value.filter { it.id != visitId })

    private fun setVisits(list: List<Visit>) {
        val sorted = list.newestFirst()
        _visits.value = sorted
        prefs.edit()
            .putString(KEY_VISITS, JSONArray(sorted.map(JsonSerialization::visitToJson)).toString())
            .apply()
    }

    private fun List<Visit>.newestFirst() =
        sortedWith(compareByDescending<Visit> { it.data }.thenByDescending { it.inicio })

    // --- Sharing & Package Creation ---

    fun createSharePackage(workoutId: String): WorkoutSharePackage? {
        val workout = _workouts.value.find { it.id == workoutId } ?: return null
        val exerciseMap = _exercises.value.associateBy { it.id }
        val referencedExercises = workout.exercicios.mapNotNull { exerciseMap[it.exercicioId] }.distinctBy { it.id }
        return WorkoutSharePackage(
            versao = 1,
            tipo = "FITTREINO_WORKOUT",
            dataCriacao = System.currentTimeMillis(),
            treino = workout,
            exercicios = referencedExercises
        )
    }

    // Identifies conflicts between package exercises and current exercises
    fun detectConflicts(pkg: WorkoutSharePackage): List<ExerciseConflict> {
        val localByName = _exercises.value.associateBy { it.nome.trim().lowercase() }
        val conflicts = mutableListOf<ExerciseConflict>()
        pkg.exercicios.forEach { incoming ->
            val localMatch = localByName[incoming.nome.trim().lowercase()]
            if (localMatch != null) {
                conflicts.add(ExerciseConflict(incoming = incoming, localExisting = localMatch))
            }
        }
        return conflicts
    }

    data class ExerciseConflict(
        val incoming: Exercise,
        val localExisting: Exercise
    )

    fun importSharePackage(
        pkg: WorkoutSharePackage,
        resolutions: Map<String, ConflictAction> // Keyed by incoming.id
    ): Workout {
        val currentExercises = _exercises.value.toMutableList()
        val idMapping = mutableMapOf<String, String>() // incoming exercise ID -> resolved local exercise ID

        for (incoming in pkg.exercicios) {
            val localExisting = currentExercises.find { it.nome.trim().equals(incoming.nome.trim(), ignoreCase = true) }
            if (localExisting != null) {
                val action = resolutions[incoming.id] ?: ConflictAction.USE_EXISTING
                when (action) {
                    ConflictAction.USE_EXISTING -> {
                        idMapping[incoming.id] = localExisting.id
                    }
                    ConflictAction.CREATE_COPY -> {
                        val newId = UUID.randomUUID().toString()
                        val newExercise = incoming.copy(
                            id = newId,
                            nome = uniqueName("${incoming.nome} (Importado)", currentExercises)
                        )
                        currentExercises.add(newExercise)
                        idMapping[incoming.id] = newId
                    }
                    ConflictAction.REPLACE_EXISTING -> {
                        val index = currentExercises.indexOfFirst { it.id == localExisting.id }
                        if (index != -1) {
                            val updated = incoming.copy(id = localExisting.id)
                            currentExercises[index] = updated
                        }
                        idMapping[incoming.id] = localExisting.id
                    }
                }
            } else {
                // O da biblioteca mantém o ID, que leva ao desenho; os demais ganham um novo para não colidir
                val keepsId = ExerciseCatalog.isLibraryId(incoming.id) && currentExercises.none { it.id == incoming.id }
                val newId = if (keepsId) incoming.id else UUID.randomUUID().toString()
                val newExercise = incoming.copy(id = newId)
                currentExercises.add(newExercise)
                idMapping[incoming.id] = newId
            }
        }

        // Save updated exercises
        _exercises.value = currentExercises
        saveExercisesToPrefs(currentExercises)

        // Build new workout with remapped exercise IDs and a unique workout ID
        // Referências sem exercício correspondente são descartadas
        val localIds = currentExercises.map { it.id }.toSet()
        val remappedRefs = pkg.treino.exercicios.mapNotNull { ref ->
            val mappedId = idMapping[ref.exercicioId] ?: ref.exercicioId.takeIf { it in localIds }
            mappedId?.let { ref.copy(exercicioId = it) }
        }
        val importedWorkout = Workout(
            id = UUID.randomUUID().toString(),
            nome = pkg.treino.nome,
            descricao = pkg.treino.descricao,
            exercicios = remappedRefs
        )

        val updatedWorkouts = _workouts.value + importedWorkout
        _workouts.value = updatedWorkouts
        saveWorkoutsToPrefs(updatedWorkouts)

        return importedWorkout
    }

    // --- Full Backup ---

    fun exportFullBackup(): FullBackupPackage {
        return FullBackupPackage(
            versao = 1,
            tipo = "FITTREINO_BACKUP_COMPLETO",
            dataExportacao = System.currentTimeMillis(),
            exercicios = _exercises.value,
            treinos = _workouts.value,
            visitas = _visits.value,
            registros = _sessions.value,
            medidas = _bodyRecords.value
        )
    }

    fun importFullBackup(backup: FullBackupPackage, replaceAll: Boolean) {
        if (replaceAll) {
            _exercises.value = backup.exercicios
            _workouts.value = backup.treinos
            saveExercisesToPrefs(backup.exercicios)
            saveWorkoutsToPrefs(backup.treinos)
            setVisits(backup.visitas)
            setSessions(backup.registros)
            setBodyRecords(backup.medidas)
        } else {
            // Merge: o mesmo ID é atualizado; mesmo nome com outro ID reaproveita o exercício local
            val byId = _exercises.value.associateByTo(LinkedHashMap()) { it.id }
            val idMapping = mutableMapOf<String, String>()
            backup.exercicios.forEach { incoming ->
                val others = byId.values.filter { it.id != incoming.id }
                val sameName = others.find { it.nome.trim().equals(incoming.nome.trim(), ignoreCase = true) }
                when {
                    sameName == null -> byId[incoming.id] = incoming
                    incoming.id in byId -> byId[incoming.id] = incoming.copy(nome = uniqueName(incoming.nome, others))
                    else -> idMapping[incoming.id] = sameName.id
                }
            }
            val mergedExercises = byId.values.toList()

            val workoutsById = _workouts.value.associateByTo(LinkedHashMap()) { it.id }
            backup.treinos.forEach { incoming ->
                workoutsById[incoming.id] = incoming.copy(
                    exercicios = incoming.exercicios.map { ref ->
                        ref.copy(exercicioId = idMapping[ref.exercicioId] ?: ref.exercicioId)
                    }
                )
            }
            val mergedWorkouts = workoutsById.values.toList()

            _exercises.value = mergedExercises
            _workouts.value = mergedWorkouts
            saveExercisesToPrefs(mergedExercises)
            saveWorkoutsToPrefs(mergedWorkouts)

            val importedVisitIds = backup.visitas.map { it.id }.toSet()
            setVisits(_visits.value.filter { it.id !in importedVisitIds } + backup.visitas)

            val importedSessionIds = backup.registros.map { it.id }.toSet()
            val importedSessions = backup.registros.map { session ->
                session.copy(exercicios = session.exercicios.map { it.copy(exercicioId = idMapping[it.exercicioId] ?: it.exercicioId) })
            }
            setSessions(_sessions.value.filter { it.id !in importedSessionIds } + importedSessions)

            val importedBodyIds = backup.medidas.map { it.id }.toSet()
            setBodyRecords(_bodyRecords.value.filter { it.id !in importedBodyIds } + backup.medidas)
        }
    }

    private fun uniqueName(base: String, existing: Collection<Exercise>): String {
        val taken = existing.map { it.nome.trim().lowercase() }.toSet()
        if (base.trim().lowercase() !in taken) return base
        return generateSequence(2) { it + 1 }
            .map { "$base ($it)" }
            .first { it.trim().lowercase() !in taken }
    }

    /** Visitas e treinos concluídos são registros pessoais e não fazem parte da lista padrão, por isso são mantidas. */
    fun resetToDefaults() {
        val defExercises = InitialData.getDefaultExercises()
        val defWorkouts = InitialData.getDefaultWorkouts()
        _exercises.value = defExercises
        _workouts.value = defWorkouts
        saveExercisesToPrefs(defExercises)
        saveWorkoutsToPrefs(defWorkouts)
    }

    companion object {
        private const val KEY_EXERCISES = "key_exercises_json"
        private const val KEY_WORKOUTS = "key_workouts_json"
        private const val KEY_VISITS = "key_visits_json"
        private const val KEY_SESSIONS = "key_sessions_json"
        private const val KEY_BODY = "key_body_json"
        private const val KEY_ACTIVE_WORKOUT = "key_active_workout_json"
        private const val KEY_CATALOG_VERSION = "catalog_version"
        private const val SUFFIX_CORRUPTED = "_corrompido"
    }
}
