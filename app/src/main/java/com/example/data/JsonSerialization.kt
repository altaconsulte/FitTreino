package com.example.data

import android.util.Base64
import com.example.model.Exercise
import com.example.model.FullBackupPackage
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSharePackage
import com.example.util.Limits
import com.example.util.readTextLimited
import com.example.util.sanitizeCarga
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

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
        return Exercise(
            id = json.idOrNew(),
            nome = json.requiredName(),
            grupoMuscular = MuscleGroup.fromString(json.text("grupoMuscular", "OUTRO")),
            series = json.optInt("series", 3).coerceIn(Limits.SERIES),
            repeticoes = json.text("repeticoes", "10-12"),
            carga = json.cargaOrNull("carga"),
            descansoSegundos = json.optInt("descansoSegundos", 60).coerceIn(Limits.DESCANSO_SEGUNDOS),
            observacoes = json.text("observacoes", "")
        )
    }

    // optString devolve a palavra "null" quando o valor é nulo; aqui usamos o padrão.
    private fun JSONObject.text(key: String, default: String): String =
        if (isNull(key)) default else optString(key, default)

    // IDs vazios ou repetidos derrubam as listas do Compose, então geramos um novo.
    private fun JSONObject.idOrNew(): String =
        text("id", "").ifBlank { UUID.randomUUID().toString() }

    private fun JSONObject.requiredName(): String =
        text("nome", "").trim().ifEmpty { throw IllegalArgumentException("item sem nome") }

    private fun JSONObject.cargaOrNull(key: String): Double? =
        if (isNull(key)) null else optDouble(key).sanitizeCarga()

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
        return WorkoutExerciseRef(
            exercicioId = json.getString("exercicioId"),
            seriesOverride = if (json.isNull("seriesOverride")) null else json.optInt("seriesOverride", 3).coerceIn(Limits.SERIES),
            repeticoesOverride = if (json.isNull("repeticoesOverride")) null else json.optString("repeticoesOverride"),
            cargaOverride = json.cargaOrNull("cargaOverride"),
            descansoOverride = if (json.isNull("descansoOverride")) null else json.optInt("descansoOverride", 60).coerceIn(Limits.DESCANSO_SEGUNDOS),
            observacoesOverride = if (json.isNull("observacoesOverride")) null else json.optString("observacoesOverride")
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
            id = json.idOrNew(),
            nome = json.requiredName(),
            descricao = json.text("descricao", ""),
            exercicios = refs
        )
    }

    // Workout Share Package
    private fun sharePackageToJsonObject(pkg: WorkoutSharePackage): JSONObject {
        val exercisesArray = JSONArray()
        pkg.exercicios.forEach { exercisesArray.put(exerciseToJson(it)) }
        return JSONObject().apply {
            put("versao", pkg.versao)
            put("tipo", pkg.tipo)
            put("dataCriacao", pkg.dataCriacao)
            put("treino", workoutToJson(pkg.treino))
            put("exercicios", exercisesArray)
        }
    }

    fun sharePackageToJson(pkg: WorkoutSharePackage): String = sharePackageToJsonObject(pkg).toString(2)

    /**
     * Código de texto do treino: JSON compacto -> gzip -> Base64.
     * Sem a compressão, um treino comum passa do limite de dados de um QR Code.
     */
    fun sharePackageToBase64(pkg: WorkoutSharePackage): String {
        val json = sharePackageToJsonObject(pkg).toString()
        val buffer = ByteArrayOutputStream()
        GZIPOutputStream(buffer).use { it.write(json.toByteArray(StandardCharsets.UTF_8)) }
        return Base64.encodeToString(buffer.toByteArray(), Base64.NO_WRAP)
    }

    /** Aceita o código atual (comprimido) e o antigo (Base64 puro). */
    private fun decodeCode(code: String): String? {
        val bytes = try {
            Base64.decode(code, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val isGzip = bytes.size > 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()
        val text = if (isGzip) {
            GZIPInputStream(bytes.inputStream()).use { it.readTextLimited() }
        } else {
            String(bytes, StandardCharsets.UTF_8)
        }
        return text.trim().takeIf { it.startsWith("{") }
    }

    private fun extractJson(rawInput: String): String {
        val trimmed = rawInput.trim().removePrefix("\uFEFF")
        if (trimmed.startsWith("{")) return trimmed
        decodeCode(trimmed)?.let { return it }
        // A pessoa pode ter colado a mensagem inteira do WhatsApp: procura o código dentro dela.
        return CODE_REGEX.findAll(trimmed)
            .map { it.value }
            .sortedByDescending { it.length }
            .firstNotNullOfOrNull { decodeCode(it) }
            ?: throw IllegalArgumentException("código inválido")
    }

    private val CODE_REGEX = Regex("[A-Za-z0-9+/]{40,}={0,2}")

    fun parseSharePackage(rawInput: String): Result<WorkoutSharePackage> {
        return try {
            val jsonString = extractJson(rawInput)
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
                    exercicios = exercicios.distinctBy { it.id }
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
            val exArray = root.optJSONArray("exercicios")
            val trArray = root.optJSONArray("treinos")
            if (exArray == null || trArray == null) {
                return Result.failure(IllegalArgumentException("Este arquivo não é um backup do FitTreino."))
            }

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
                    exercicios = exercicios.distinctBy { it.id },
                    treinos = treinos.distinctBy { it.id }
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Arquivo de backup inválido: ${e.localizedMessage}"))
        }
    }
}
