package com.example.data

import android.util.Base64
import com.example.model.ActiveExercise
import com.example.model.ActiveWorkout
import com.example.model.BodyMeasure
import com.example.model.BodyRecord
import com.example.model.Exercise
import com.example.model.ExerciseLog
import com.example.model.FullBackupPackage
import com.example.model.LoadUnit
import com.example.model.MuscleGroup
import com.example.model.SetDraft
import com.example.model.SetLog
import com.example.model.Visit
import com.example.model.Workout
import com.example.model.WorkoutEvaluation
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSession
import com.example.model.WorkoutSharePackage
import com.example.util.Limits
import com.example.util.MINUTES_IN_DAY
import com.example.util.isoToUtcMillis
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
            put("maquina", exercise.maquina)
            put("observacoes", exercise.observacoes)
        }
    }

    fun exerciseFromJson(json: JSONObject): Exercise {
        return Exercise(
            id = json.idOrNew(),
            nome = json.requiredName(),
            grupoMuscular = MuscleGroup.fromString(json.text("grupoMuscular", "OUTRO")),
            maquina = json.text("maquina", "").ifBlank { defaultMachineFor(json) },
            observacoes = json.text("observacoes", "")
        )
    }

    // Os exercícios padrão de versões antigas não tinham máquina: completa se o cadastro ainda é o original.
    private fun defaultMachineFor(json: JSONObject): String =
        if (json.has("maquina")) "" else defaultMachines[json.text("id", "") to json.text("nome", "")].orEmpty()

    private val defaultMachines by lazy {
        InitialData.getDefaultExercises().associate { (it.id to it.nome) to it.maquina }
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

    // As chaves "...Override" são as das primeiras versões, mantidas para que os arquivos
    // e códigos circulem entre versões diferentes do app.
    fun workoutRefToJson(ref: WorkoutExerciseRef): JSONObject {
        return JSONObject().apply {
            put("exercicioId", ref.exercicioId)
            put("seriesOverride", ref.series)
            put("repeticoesOverride", ref.repeticoes)
            put("cargaOverride", ref.carga ?: JSONObject.NULL)
            put("descansoOverride", ref.descansoSegundos)
            put("observacoesOverride", ref.observacoes ?: JSONObject.NULL)
            putUnit(ref.unidade)
            ref.combo?.let { put("combo", it) }
        }
    }

    // Só quando não é kg: versões antigas do app não conhecem estas chaves, e o QR Code fica menor
    private fun JSONObject.putUnit(unit: LoadUnit): JSONObject = apply {
        if (unit.cardio) put("cardio", true)
        if (unit.emUnidades) {
            put("pesoEmUnidades", true)
            unit.kgPorUnidade?.let { put("kgPorUnidade", it) }
        }
    }

    private fun JSONObject.unit(): LoadUnit = when {
        optBoolean("cardio") -> LoadUnit.CARDIO
        optBoolean("pesoEmUnidades") -> LoadUnit(true, cargaOrNull("kgPorUnidade")?.takeIf { it > 0 })
        else -> LoadUnit()
    }

    /**
     * @param legacyExercise exercício em JSON. Nas primeiras versões, séries, repetições, carga e
     * intervalo ficavam nele e valiam para os treinos que não os personalizavam.
     */
    fun workoutRefFromJson(json: JSONObject, legacyExercise: JSONObject? = null): WorkoutExerciseRef {
        fun source(refKey: String, exerciseKey: String): Pair<JSONObject, String>? = when {
            !json.isNull(refKey) -> json to refKey
            legacyExercise != null && !legacyExercise.isNull(exerciseKey) -> legacyExercise to exerciseKey
            else -> null
        }
        return WorkoutExerciseRef(
            exercicioId = json.getString("exercicioId"),
            series = source("seriesOverride", "series")
                ?.let { (from, key) -> from.optInt(key, WorkoutExerciseRef.DEFAULT_SERIES).coerceIn(Limits.SERIES) }
                ?: WorkoutExerciseRef.DEFAULT_SERIES,
            repeticoes = source("repeticoesOverride", "repeticoes")
                ?.let { (from, key) -> from.optString(key).trim().ifEmpty { null } }
                ?: WorkoutExerciseRef.DEFAULT_REPETICOES,
            carga = source("cargaOverride", "carga")?.let { (from, key) -> from.cargaOrNull(key) },
            descansoSegundos = source("descansoOverride", "descansoSegundos")
                ?.let { (from, key) -> from.optInt(key, WorkoutExerciseRef.DEFAULT_DESCANSO).coerceIn(Limits.DESCANSO_SEGUNDOS) }
                ?: WorkoutExerciseRef.DEFAULT_DESCANSO,
            observacoes = if (json.isNull("observacoesOverride")) null else json.optString("observacoesOverride"),
            unidade = json.unit(),
            combo = json.optInt("combo").takeIf { it > 0 }
        )
    }

    /** Exercícios em JSON por ID, para resolver treinos no formato antigo. */
    fun indexById(exercises: JSONArray?): Map<String, JSONObject> {
        if (exercises == null) return emptyMap()
        return (0 until exercises.length())
            .mapNotNull { exercises.optJSONObject(it) }
            .associateBy { it.optString("id") }
    }

    /** Indica que o exercício ainda guarda a prescrição, como nas primeiras versões. */
    fun isLegacyExercise(json: JSONObject): Boolean =
        listOf("series", "repeticoes", "carga", "descansoSegundos").any { json.has(it) }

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

    fun workoutFromJson(json: JSONObject, exercisesById: Map<String, JSONObject> = emptyMap()): Workout {
        val refs = mutableListOf<WorkoutExerciseRef>()
        val array = json.optJSONArray("exercicios")
        if (array != null) {
            for (i in 0 until array.length()) {
                val ref = array.getJSONObject(i)
                refs.add(workoutRefFromJson(ref, exercisesById[ref.optString("exercicioId")]))
            }
        }
        return Workout(
            id = json.idOrNew(),
            nome = json.requiredName(),
            descricao = json.text("descricao", ""),
            exercicios = refs
        )
    }

    fun sessionToJson(session: WorkoutSession): JSONObject {
        return JSONObject().apply {
            put("id", session.id)
            put("treinoId", session.treinoId)
            put("treino", session.treinoNome)
            put("data", session.data)
            put("inicio", session.inicio)
            if (session.observacao.isNotEmpty()) put("observacao", session.observacao)
            if (session.avaliacao.isNotEmpty()) put("avaliacao", session.avaliacao)
            put("exercicios", JSONArray(session.exercicios.map { log ->
                JSONObject()
                    .putUnit(log.unidade)
                    .put("exercicioId", log.exercicioId)
                    .put("nome", log.nome)
                    .put("series", JSONArray(log.series.map { set ->
                        JSONObject()
                            .put("repeticoes", set.repeticoes ?: JSONObject.NULL)
                            .put("carga", set.carga ?: JSONObject.NULL)
                    }))
            }))
        }
    }

    fun sessionFromJson(json: JSONObject): WorkoutSession {
        return WorkoutSession(
            id = json.idOrNew(),
            treinoId = json.text("treinoId", ""),
            treinoNome = json.text("treino", "Treino"),
            data = json.validDate(),
            inicio = json.getInt("inicio").coerceIn(0, MINUTES_IN_DAY - 1),
            observacao = json.text("observacao", "").take(Limits.OBSERVACAO_CHARS),
            avaliacao = json.text("avaliacao", "").take(Limits.OBSERVACAO_CHARS),
            exercicios = json.getJSONArray("exercicios").objects().map { log ->
                ExerciseLog(
                    exercicioId = log.getString("exercicioId"),
                    nome = log.requiredName(),
                    series = log.getJSONArray("series").objects().map { set ->
                        SetLog(
                            repeticoes = if (set.isNull("repeticoes")) null else set.optInt("repeticoes").takeIf { it in Limits.REPETICOES },
                            carga = set.cargaOrNull("carga")
                        )
                    }.filterNot { it.isEmpty },
                    unidade = log.unit()
                )
            }
        )
    }

    fun activeWorkoutToJson(active: ActiveWorkout): JSONObject {
        fun setToJson(set: SetDraft) = JSONObject().put("reps", set.reps).put("carga", set.carga)
        return JSONObject().apply {
            put("treinoId", active.treinoId)
            put("treino", active.treinoNome)
            put("data", active.data)
            put("inicio", active.inicio)
            put("observacao", active.observacao)
            put("exercicios", JSONArray(active.exercicios.map { exercise ->
                JSONObject()
                    .putUnit(exercise.unidade)
                    .put("exercicioId", exercise.exercicioId)
                    .put("nome", exercise.nome)
                    .put("planejado", setToJson(exercise.planned))
                    .put("series", JSONArray(exercise.sets.map(::setToJson)))
                    .put("pulado", exercise.skipped)
            }))
        }
    }

    fun activeWorkoutFromJson(json: JSONObject): ActiveWorkout {
        fun setFromJson(set: JSONObject) = SetDraft(set.getString("reps"), set.getString("carga"))
        return ActiveWorkout(
            treinoId = json.getString("treinoId"),
            treinoNome = json.getString("treino"),
            data = json.validDate(),
            inicio = json.getInt("inicio"),
            observacao = json.text("observacao", ""),
            exercicios = json.getJSONArray("exercicios").objects().map { exercise ->
                ActiveExercise(
                    exercicioId = exercise.getString("exercicioId"),
                    nome = exercise.getString("nome"),
                    planned = setFromJson(exercise.getJSONObject("planejado")),
                    sets = exercise.getJSONArray("series").objects().map(::setFromJson),
                    skipped = exercise.getBoolean("pulado"),
                    unidade = exercise.unit()
                )
            }
        )
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.validDate(): String =
        getString("data").also { requireNotNull(isoToUtcMillis(it)) { "Data inválida" } }

    fun visitToJson(visit: Visit): JSONObject {
        return JSONObject().apply {
            put("id", visit.id)
            put("data", visit.data)
            put("inicio", visit.inicio)
            put("fim", visit.fim ?: JSONObject.NULL)
            put("referencia", visit.referencia)
            put("observacao", visit.observacao)
            visit.treino?.let { put("treino", sessionToJson(it)) }
        }
    }

    fun visitFromJson(json: JSONObject): Visit {
        val data = json.getString("data")
        val inicio = json.getInt("inicio")
        require(isoToUtcMillis(data) != null && inicio in 0 until MINUTES_IN_DAY) { "visita com data ou hora inválida" }
        return Visit(
            id = json.idOrNew(),
            data = data,
            inicio = inicio,
            fim = if (json.isNull("fim")) null else json.optInt("fim").takeIf { it > inicio && it < MINUTES_IN_DAY },
            referencia = json.text("referencia", "").take(Limits.REFERENCIA_CHARS),
            observacao = json.text("observacao", "").take(Limits.OBSERVACAO_CHARS),
            treino = json.optJSONObject("treino")?.let { runCatching { sessionFromJson(it) }.getOrNull() }
        )
    }

    fun bodyRecordToJson(record: BodyRecord): JSONObject = JSONObject().apply {
        put("id", record.id)
        put("data", record.data)
        put("valores", JSONObject().also { values -> record.valores.forEach { (measure, value) -> values.put(measure.name, value) } })
    }

    fun bodyRecordFromJson(json: JSONObject): BodyRecord {
        val values = json.getJSONObject("valores")
        return BodyRecord(
            id = json.idOrNew(),
            data = json.validDate(),
            valores = BodyMeasure.entries.mapNotNull { measure ->
                values.cargaOrNull(measure.name)?.takeIf { it > 0 }?.let { measure to it }
            }.toMap()
        ).also { require(it.valores.isNotEmpty()) { "medidas vazias" } }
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

    /**
     * Código de texto do treino: JSON compacto -> gzip -> Base64.
     * Sem a compressão, um treino comum passa do limite de dados de um QR Code.
     */
    fun sharePackageToBase64(pkg: WorkoutSharePackage): String = encodeCode(sharePackageToJsonObject(pkg))

    private fun encodeCode(content: JSONObject): String {
        val json = content.toString()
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

    /** Código de um treino realizado, para quem acompanha o aluno importar. */
    fun sessionToBase64(session: WorkoutSession): String =
        encodeCode(JSONObject().put("versao", 1).put("tipo", SESSION_TYPE).put("registro", sessionToJson(session)))

    /** Aceita o código sozinho ou a mensagem inteira em que ele veio. */
    fun parseSession(rawInput: String): Result<WorkoutSession> = runCatching {
        val root = JSONObject(extractJson(rawInput))
        require(root.optString("tipo") == SESSION_TYPE) { "não é um treino realizado" }
        sessionFromJson(root.getJSONObject("registro")).also { require(it.exercicios.isNotEmpty()) { "treino vazio" } }
    }

    /** Código da resposta do personal, que volta para o treino do aluno. */
    fun evaluationToBase64(evaluation: WorkoutEvaluation): String = encodeCode(
        JSONObject().put("versao", 1).put("tipo", EVALUATION_TYPE).put("registroId", evaluation.registroId).put("texto", evaluation.texto)
    )

    fun parseEvaluation(rawInput: String): Result<WorkoutEvaluation> = runCatching {
        val root = JSONObject(extractJson(rawInput))
        require(root.optString("tipo") == EVALUATION_TYPE) { "não é uma avaliação" }
        WorkoutEvaluation(root.getString("registroId"), root.getString("texto").trim().take(Limits.OBSERVACAO_CHARS))
            .also { require(it.texto.isNotEmpty()) { "avaliação vazia" } }
    }

    private const val SESSION_TYPE = "FITTREINO_REGISTRO"
    private const val EVALUATION_TYPE = "FITTREINO_AVALIACAO"

    fun parseSharePackage(rawInput: String): Result<WorkoutSharePackage> {
        return try {
            val jsonString = extractJson(rawInput)
            val root = JSONObject(jsonString)
            val tipo = root.optString("tipo")
            if (tipo != "FITTREINO_WORKOUT" && !root.has("treino")) {
                return Result.failure(IllegalArgumentException("Formato incompatível: o código não contém um treino do FitTreino."))
            }
            val treinoJson = root.getJSONObject("treino")
            val treino = workoutFromJson(treinoJson, indexById(root.optJSONArray("exercicios")))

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
            put("visitas", JSONArray(pkg.visitas.map(::visitToJson)))
            put("registros", JSONArray(pkg.registros.map(::sessionToJson)))
            put("medidas", JSONArray(pkg.medidas.map(::bodyRecordToJson)))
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

            val exercisesById = indexById(exArray)
            val treinos = mutableListOf<Workout>()
            for (i in 0 until trArray.length()) {
                treinos.add(workoutFromJson(trArray.getJSONObject(i), exercisesById))
            }

            // Backups de versões antigas não têm visitas nem registros de treino
            val visitsArray = root.optJSONArray("visitas") ?: JSONArray()
            val visitas = (0 until visitsArray.length()).map { visitFromJson(visitsArray.getJSONObject(it)) }
            val registros = (root.optJSONArray("registros") ?: JSONArray()).objects().map(::sessionFromJson)
            val medidas = (root.optJSONArray("medidas") ?: JSONArray()).objects().map(::bodyRecordFromJson)

            Result.success(
                FullBackupPackage(
                    versao = root.optInt("versao", 1),
                    tipo = root.optString("tipo", "FITTREINO_BACKUP_COMPLETO"),
                    dataExportacao = root.optLong("dataExportacao", System.currentTimeMillis()),
                    exercicios = exercicios.distinctBy { it.id },
                    treinos = treinos.distinctBy { it.id },
                    visitas = visitas.distinctBy { it.id },
                    registros = registros.distinctBy { it.id },
                    medidas = medidas.distinctBy { it.id }
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Arquivo de backup inválido: ${e.localizedMessage}"))
        }
    }
}
