package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.Exercise
import com.example.model.FullBackupPackage
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSharePackage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.util.UUID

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

    init {
        loadData()
    }

    private fun loadData() {
        val exercisesJson = prefs.getString(KEY_EXERCISES, null)
        val workoutsJson = prefs.getString(KEY_WORKOUTS, null)

        val loadedExercises = if (exercisesJson.isNullOrBlank()) {
            val defaults = InitialData.getDefaultExercises()
            saveExercisesToPrefs(defaults)
            defaults
        } else {
            try {
                val array = JSONArray(exercisesJson)
                val list = mutableListOf<Exercise>()
                for (i in 0 until array.length()) {
                    list.add(JsonSerialization.exerciseFromJson(array.getJSONObject(i)))
                }
                list
            } catch (e: Exception) {
                InitialData.getDefaultExercises()
            }
        }

        val loadedWorkouts = if (workoutsJson.isNullOrBlank()) {
            val defaults = InitialData.getDefaultWorkouts()
            saveWorkoutsToPrefs(defaults)
            defaults
        } else {
            try {
                val array = JSONArray(workoutsJson)
                val list = mutableListOf<Workout>()
                for (i in 0 until array.length()) {
                    list.add(JsonSerialization.workoutFromJson(array.getJSONObject(i)))
                }
                list
            } catch (e: Exception) {
                InitialData.getDefaultWorkouts()
            }
        }

        _exercises.value = loadedExercises
        _workouts.value = loadedWorkouts
    }

    private fun saveExercisesToPrefs(list: List<Exercise>) {
        val array = JSONArray()
        list.forEach { array.put(JsonSerialization.exerciseToJson(it)) }
        prefs.edit().putString(KEY_EXERCISES, array.toString()).apply()
    }

    private fun saveWorkoutsToPrefs(list: List<Workout>) {
        val array = JSONArray()
        list.forEach { array.put(JsonSerialization.workoutToJson(it)) }
        prefs.edit().putString(KEY_WORKOUTS, array.toString()).apply()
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

    fun replaceExerciseInWorkouts(oldExerciseId: String, newExerciseId: String) {
        val updatedWorkouts = _workouts.value.map { workout ->
            val updatedRefs = workout.exercicios.map { ref ->
                if (ref.exercicioId == oldExerciseId) ref.copy(exercicioId = newExerciseId) else ref
            }
            workout.copy(exercicios = updatedRefs)
        }
        _workouts.value = updatedWorkouts
        saveWorkoutsToPrefs(updatedWorkouts)

        // Then delete the old exercise
        val updatedExercises = _exercises.value.filter { it.id != oldExerciseId }
        _exercises.value = updatedExercises
        saveExercisesToPrefs(updatedExercises)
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

    fun deleteWorkout(workoutId: String) {
        val updated = _workouts.value.filter { it.id != workoutId }
        _workouts.value = updated
        saveWorkoutsToPrefs(updated)
    }

    // --- Sharing & Package Creation ---

    fun createSharePackage(workoutId: String): WorkoutSharePackage? {
        val workout = _workouts.value.find { it.id == workoutId } ?: return null
        val exerciseMap = _exercises.value.associateBy { it.id }
        val referencedExercises = workout.exercicios.mapNotNull { exerciseMap[it.exercicioId] }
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
                            nome = "${incoming.nome} (Importado)"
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
                // No conflict, create with new ID to prevent ID collisions
                val newId = UUID.randomUUID().toString()
                val newExercise = incoming.copy(id = newId)
                currentExercises.add(newExercise)
                idMapping[incoming.id] = newId
            }
        }

        // Save updated exercises
        _exercises.value = currentExercises
        saveExercisesToPrefs(currentExercises)

        // Build new workout with remapped exercise IDs and a unique workout ID
        val remappedRefs = pkg.treino.exercicios.map { ref ->
            val mappedId = idMapping[ref.exercicioId] ?: ref.exercicioId
            ref.copy(exercicioId = mappedId)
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
            treinos = _workouts.value
        )
    }

    fun importFullBackup(backup: FullBackupPackage, replaceAll: Boolean): Unit {
        if (replaceAll) {
            _exercises.value = backup.exercicios
            _workouts.value = backup.treinos
            saveExercisesToPrefs(backup.exercicios)
            saveWorkoutsToPrefs(backup.treinos)
        } else {
            // Merge
            val existingExMap = _exercises.value.associateBy { it.id }.toMutableMap()
            backup.exercicios.forEach { existingExMap[it.id] = it }
            val mergedExercises = existingExMap.values.toList()

            val existingWkMap = _workouts.value.associateBy { it.id }.toMutableMap()
            backup.treinos.forEach { existingWkMap[it.id] = it }
            val mergedWorkouts = existingWkMap.values.toList()

            _exercises.value = mergedExercises
            _workouts.value = mergedWorkouts
            saveExercisesToPrefs(mergedExercises)
            saveWorkoutsToPrefs(mergedWorkouts)
        }
    }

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
    }
}
