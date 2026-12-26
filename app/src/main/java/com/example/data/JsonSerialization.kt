package com.example.data

import android.util.Base64
import com.example.model.Exercise
import com.example.model.FullBackupPackage
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSharePackage
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets

object JsonSerialization {

    fun exerciseToJson(exercise: Exercise): JSONObject {
        return JSONObject().apply {
            put("id", exercise.id)
            put("nome", exercise.nome)
            put("grupoMuscular", exercise.grupoMuscular.name)
            put("series", exercise.series)
            put("repeticoes", exercise.repeticoes)
            if (exercise.carga != null) put("carga", exercise.carga) else put("carga", JSONObject.NULL)
            put("descansoSegundos", exercise.descansoSegundos)
            put("observacoes", exercise.observacoes)
        }
    }

    fun exerciseFromJson(json: JSONObject): Exercise {
        val cargaVal = if (json.isNull("carga")) null else json.optDouble("carga")
        val grupoStr = json.optString("grupoMuscular", "OUTRO")
        return Exercise(
            id = json.optString("id"),
            nome = json.getString("nome"),
            grupoMuscular = MuscleGroup.fromString(grupoStr),
            series = json.optInt("series", 3),
            repeticoes = json.optString("repeticoes", "10-12"),
            carga = cargaVal,
            descansoSegundos = json.optInt("descansoSegundos", 60),
            observacoes = json.optString("observacoes", "")
        )
    }

    fun workoutRefToJson(ref: WorkoutExerciseRef): JSONObject {
        return JSONObject().apply {
            put("exercicioId", ref.exercicioId)
            if (ref.seriesOverride != null) put("seriesOverride", ref.seriesOverride) else put("seriesOverride", JSONObject.NULL)
            if (ref.repeticoesOverride != null) put("repeticoesOverride", ref.repeticoesOverride) else put("repeticoesOverride", JSONObject.NULL)
            if (ref.cargaOverride != null) put("cargaOverride", ref.cargaOverride) else put("cargaOverride", JSONObject.NULL)
            if (ref.descansoOverride != null) put("descansoOverride", ref.descansoOverride) else put("descansoOverride", JSONObject.NULL)
            if (ref.observacoesOverride != null) put("observacoesOverride", ref.observacoesOverride) else put("observacoesOverride", JSONObject.NULL)
        }
    }

    fun workoutRefFromJson(json: JSONObject): WorkoutExerciseRef {
        val series = if (json.isNull("seriesOverride")) null else json.optInt("seriesOverride")
        val reps = if (json.isNull("repeticoesOverride")) null else json.optString("repeticoesOverride")
        val carga = if (json.isNull("cargaOverride")) null else json.optDouble("cargaOverride")
        val descanso = if (json.isNull("descansoOverride")) null else json.optInt("descansoOverride")
        val obs = if (json.isNull("observacoesOverride")) null else json.optString("observacoesOverride")
        return WorkoutExerciseRef(
            exercicioId = json.getString("exercicioId"),
            seriesOverride = series,
            repeticoesOverride = reps,
            cargaOverride = carga,
            descansoOverride = descanso,
            observacoesOverride = obs
        )
    }

    fun workoutToJson(workout: Workout): JSONObject {
        val array = JSONArray()
        workout.exercicios.forEach { array.put(workoutRefToJson(it)) }
        return JSONObject().apply {
            put("id", workout.id)
            put("nome", workout.nome)
            put("descricao", workout.descricao)
            put("exercicios", array)
        }
    }

    fun workoutFromJson(json: JSONObject): Workout {
        val refs = mutableListOf<WorkoutExerciseRef>()
        val array = json.optJSONArray("exercicios")
        if (array != null) {
            for (i in 0 until array.length()) {
                refs.add(workoutRefFromJson(array.getJSONObject(i)))
            }
        }
        return Workout(
            id = json.optString("id"),
            nome = json.getString("nome"),
            descricao = json.optString("descricao", ""),
            exercicios = refs
        )
    }

    // Workout Share Package
    fun sharePackageToJson(pkg: WorkoutSharePackage): String {
        val exercisesArray = JSONArray()
        pkg.exercicios.forEach { exercisesArray.put(exerciseToJson(it)) }
        val root = JSONObject().apply {
            put("versao", pkg.versao)
            put("tipo", pkg.tipo)
            put("dataCriacao", pkg.dataCriacao)
            put("treino", workoutToJson(pkg.treino))
            put("exercicios", exercisesArray)
        }
        return root.toString(2)
    }

    fun sharePackageToBase64(pkg: WorkoutSharePackage): String {
        val json = sharePackageToJson(pkg)
        return Base64.encodeToString(json.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
    }

    fun parseSharePackage(rawInput: String): Result<WorkoutSharePackage> {
        return try {
            val trimmed = rawInput.trim()
            val jsonString = if (trimmed.startsWith("{")) {
                trimmed
            } else {
                // Try Base64 decoding
                val decoded = Base64.decode(trimmed, Base64.DEFAULT)
                String(decoded, StandardCharsets.UTF_8)
            }
            val root = JSONObject(jsonString)
            val tipo = root.optString("tipo")
            if (tipo != "FITTREINO_WORKOUT" && !root.has("treino")) {
                return Result.failure(IllegalArgumentException("Formato incompatível: o código não contém um treino do FitTreino."))
            }
            val treinoJson = root.getJSONObject("treino")
            val treino = workoutFromJson(treinoJson)

            val exerciciosArray = root.optJSONArray("exercicios") ?: JSONArray()
            val exercicios = mutableListOf<Exercise>()
            for (i in 0 until exerciciosArray.length()) {
                exercicios.add(exerciseFromJson(exerciciosArray.getJSONObject(i)))
            }

            Result.success(
                WorkoutSharePackage(
                    versao = root.optInt("versao", 1),
                    tipo = tipo,
                    dataCriacao = root.optLong("dataCriacao", System.currentTimeMillis()),
                    treino = treino,
                    exercicios = exercicios
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Não foi possível processar o treino: ${e.localizedMessage ?: "código inválido"}"))
        }
    }

    // Full Backup Package
    fun fullBackupToJson(pkg: FullBackupPackage): String {
        val exArray = JSONArray()
        pkg.exercicios.forEach { exArray.put(exerciseToJson(it)) }

        val trArray = JSONArray()
        pkg.treinos.forEach { trArray.put(workoutToJson(it)) }

        val root = JSONObject().apply {
            put("versao", pkg.versao)
            put("tipo", pkg.tipo)
            put("dataExportacao", pkg.dataExportacao)
            put("exercicios", exArray)
            put("treinos", trArray)
        }
        return root.toString(2)
    }

    fun parseFullBackup(jsonString: String): Result<FullBackupPackage> {
        return try {
            val root = JSONObject(jsonString.trim())
            val exArray = root.optJSONArray("exercicios") ?: JSONArray()
            val trArray = root.optJSONArray("treinos") ?: JSONArray()

            val exercicios = mutableListOf<Exercise>()
            for (i in 0 until exArray.length()) {
                exercicios.add(exerciseFromJson(exArray.getJSONObject(i)))
            }

            val treinos = mutableListOf<Workout>()
            for (i in 0 until trArray.length()) {
                treinos.add(workoutFromJson(trArray.getJSONObject(i)))
            }

            Result.success(
                FullBackupPackage(
                    versao = root.optInt("versao", 1),
                    tipo = root.optString("tipo", "FITTREINO_BACKUP_COMPLETO"),
                    dataExportacao = root.optLong("dataExportacao", System.currentTimeMillis()),
                    exercicios = exercicios,
                    treinos = treinos
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Arquivo de backup inválido: ${e.localizedMessage}"))
        }
    }
}
