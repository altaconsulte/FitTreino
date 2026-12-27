package com.example

import android.graphics.Bitmap
import android.app.Application
import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.ConflictAction
import com.example.data.FitTreinoRepository
import com.example.data.InitialData
import com.example.data.JsonSerialization
import com.example.model.Exercise
import com.example.model.ExerciseLog
import com.example.model.FullBackupPackage
import com.example.model.MuscleGroup
import com.example.model.SetLog
import com.example.model.Visit
import com.example.model.VisitFilter
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSharePackage
import com.example.ui.FitTreinoViewModel
import com.example.ui.SetDraft
import com.example.ui.components.niceTicks
import com.example.ui.theme.ThemeMode
import com.example.util.ProgressMetric
import com.example.util.QrCodeHelper
import com.example.util.formatCarga
import com.example.util.parseCarga
import com.example.util.progressOf
import com.example.util.suggestLoads
import com.example.util.valueOf
import com.example.util.visitsMessage
import com.example.util.workoutInstructions
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.ReaderException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Regressões de estabilidade: dados corrompidos, importação, QR Code e migração. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StabilityTest {

    private lateinit var app: Application
    private lateinit var repository: FitTreinoRepository

    private val prefs get() = app.getSharedPreferences("fittreino_storage", Context.MODE_PRIVATE)

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        repository = FitTreinoRepository(app)
    }

    // --- Compartilhamento ---

    @Test
    fun qrCodeOfEveryDefaultWorkoutCanBeRead() {
        InitialData.getDefaultWorkouts().forEach { workout ->
            val code = JsonSerialization.sharePackageToBase64(repository.createSharePackage(workout.id)!!)
            val bitmap = QrCodeHelper.generateQrBitmap(code)
            assertNotNull("QR Code ausente em ${workout.nome}", bitmap)

            // O conteúdo gravado na imagem é exatamente o código
            assertEquals(code, decode(bitmap!!, mapOf(DecodeHintType.PURE_BARCODE to true)))

            // O localizador do ZXing falha em alguns tamanhos; a câmera tenta vários quadros, em várias distâncias
            val seenByCamera = listOf(1024, 900, 800, 700, 600).any { size ->
                decode(Bitmap.createScaledBitmap(bitmap, size, size, true)) == code
            }
            assertTrue("QR Code ilegível em ${workout.nome}", seenByCamera)
        }
    }

    private fun decode(bitmap: Bitmap, hints: Map<DecodeHintType, Any> = emptyMap()): String? {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        return try {
            QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        } catch (_: ReaderException) {
            null
        }
    }

    @Test
    fun codeInsideAChatMessageIsAccepted() {
        val pkg = repository.createSharePackage("treino-a-peito-triceps")!!
        val message = "Olá! Olha este treino:\n\n${JsonSerialization.sharePackageToBase64(pkg)}\n\nBom treino!"
        assertEquals(pkg.treino, JsonSerialization.parseSharePackage(message).getOrThrow().treino)
    }

    @Test
    fun legacyUncompressedCodeIsStillAccepted() {
        val pkg = repository.createSharePackage("treino-a-peito-triceps")!!
        val legacy = Base64.encodeToString(JsonSerialization.sharePackageToJson(pkg).toByteArray(), Base64.NO_WRAP)
        assertEquals(pkg.treino, JsonSerialization.parseSharePackage(legacy).getOrThrow().treino)
    }

    @Test
    fun garbageCodeFailsWithoutThrowing() {
        listOf("", "abc", "{", "[]", "H4sIAAAA", "a".repeat(100)).forEach {
            assertTrue(JsonSerialization.parseSharePackage(it).isFailure)
        }
    }

    @Test
    fun repeatedAndMissingIdsBecomeUnique() {
        val json = """{"tipo":"FITTREINO_WORKOUT","treino":{"nome":"T","exercicios":[]},
            "exercicios":[{"nome":"A"},{"nome":"B"},{"id":"x","nome":"C"},{"id":"x","nome":"D"}]}"""
        val ids = JsonSerialization.parseSharePackage(json).getOrThrow().exercicios.map { it.id }
        assertEquals(3, ids.size)
        assertEquals(ids.size, ids.toSet().size)
        assertFalse(ids.any { it.isBlank() })
    }

    @Test
    fun importingTwiceAsCopyKeepsNamesUnique() {
        val pkg = repository.createSharePackage("treino-a-peito-triceps")!!
        val asCopy = pkg.exercicios.associate { it.id to ConflictAction.CREATE_COPY }
        repeat(2) { repository.importSharePackage(pkg, asCopy) }
        val names = repository.exercises.value.map { it.nome.lowercase() }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun importDropsReferencesToUnknownExercises() {
        val pkg = WorkoutSharePackage(
            treino = Workout(nome = "T", exercicios = listOf(WorkoutExerciseRef("fantasma"))),
            exercicios = emptyList()
        )
        assertTrue(repository.importSharePackage(pkg, emptyMap()).exercicios.isEmpty())
    }

    // --- Dados salvos e backup ---

    @Test
    fun oneUnreadableItemDoesNotDiscardTheOthers() {
        val raw = """[{"id":"a","nome":"Bom"},{"id":"b"},42]"""
        prefs.edit().putString("key_exercises_json", raw).commit()

        assertEquals(listOf("Bom"), FitTreinoRepository(app).exercises.value.map { it.nome })
        assertEquals(raw, prefs.getString("key_exercises_json_corrompido", null))
    }

    @Test
    fun emptyLibraryStaysEmptyAfterRestart() {
        prefs.edit().putString("key_workouts_json", "[]").commit()
        assertTrue(FitTreinoRepository(app).workouts.value.isEmpty())
    }

    @Test
    fun unrelatedJsonIsNotABackup() {
        assertTrue(JsonSerialization.parseFullBackup("{}").isFailure)
        val workoutFile = JsonSerialization.sharePackageToJson(repository.createSharePackage("treino-a-peito-triceps")!!)
        assertTrue(JsonSerialization.parseFullBackup(workoutFile).isFailure)
    }

    @Test
    fun backupMergeReusesExerciseWithSameName() {
        val incoming = Exercise(id = "outro-id", nome = "supino reto com barra", grupoMuscular = MuscleGroup.PEITO)
        val workout = Workout(id = "w", nome = "Do backup", exercicios = listOf(WorkoutExerciseRef("outro-id")))
        val before = repository.exercises.value.size

        repository.importFullBackup(FullBackupPackage(exercicios = listOf(incoming), treinos = listOf(workout)), replaceAll = false)

        assertEquals(before, repository.exercises.value.size)
        assertEquals("ex-supino-reto", repository.workouts.value.first { it.id == "w" }.exercicios.single().exercicioId)
    }

    @Test
    fun invalidWeightsAreRejected() {
        listOf("NaN", "Infinity", "1e999", "-5", "", "abc").forEach { assertNull(it, parseCarga(it)) }
        assertEquals(12.5, parseCarga("12,5")!!, 0.0)
        assertEquals("50", 50.0.formatCarga())
        assertEquals("100", 100.0.formatCarga())
        assertEquals("12,5", 12.5.formatCarga())
        assertEquals("0", 0.0.formatCarga())
    }

    // --- Migração: a prescrição saiu do exercício e foi para o treino ---

    private val legacyExercises = """[{"id":"a","nome":"Rosca","grupoMuscular":"BRACOS","series":5,
        "repeticoes":"6","carga":22.5,"descansoSegundos":75,"observacoes":"Devagar"}]"""
    private val legacyWorkout = """{"id":"w","nome":"Antigo","descricao":"","exercicios":[
        {"exercicioId":"a","seriesOverride":null,"repeticoesOverride":null,"cargaOverride":null,"descansoOverride":null},
        {"exercicioId":"a","seriesOverride":2,"repeticoesOverride":"15","cargaOverride":10,"descansoOverride":30}]}"""
    private val migratedRefs = listOf(
        WorkoutExerciseRef("a", series = 5, repeticoes = "6", carga = 22.5, descansoSegundos = 75),
        WorkoutExerciseRef("a", series = 2, repeticoes = "15", carga = 10.0, descansoSegundos = 30)
    )

    @Test
    fun savedDataFromOldVersionKeepsItsNumbers() {
        prefs.edit().putString("key_exercises_json", legacyExercises)
            .putString("key_workouts_json", "[$legacyWorkout]").commit()

        val migrated = FitTreinoRepository(app)
        assertEquals(migratedRefs, migrated.workouts.value.single().exercicios)
        assertEquals("Devagar", migrated.exercises.value.single().observacoes)

        // Editar o exercício e reabrir o app não pode apagar os números do treino
        migrated.updateExercise(migrated.exercises.value.single().copy(maquina = "Barra W"))
        val reopened = FitTreinoRepository(app)
        assertEquals(migratedRefs, reopened.workouts.value.single().exercicios)
        assertEquals("Barra W", reopened.exercises.value.single().maquina)
    }

    @Test
    fun oldFilesKeepTheirNumbers() {
        val share = """{"tipo":"FITTREINO_WORKOUT","treino":$legacyWorkout,"exercicios":$legacyExercises}"""
        assertEquals(migratedRefs, JsonSerialization.parseSharePackage(share).getOrThrow().treino.exercicios)

        val backup = """{"exercicios":$legacyExercises,"treinos":[$legacyWorkout]}"""
        assertEquals(migratedRefs, JsonSerialization.parseFullBackup(backup).getOrThrow().treinos.single().exercicios)
    }

    @Test
    fun sameExerciseCanHaveDifferentLoadsInDifferentWorkouts() {
        listOf(40.0, 60.0).forEach {
            repository.addWorkout(Workout(nome = "T$it", exercicios = listOf(WorkoutExerciseRef("ex-supino-reto", carga = it))))
        }
        val loads = FitTreinoRepository(app).workouts.value.takeLast(2).map { it.exercicios.single().carga }
        assertEquals(listOf(40.0, 60.0), loads)
    }

    @Test
    fun replacingAnExerciseDoesNotCarryItsWeightOver() {
        repository.replaceExerciseInWorkouts("ex-supino-reto", "ex-rosca-direta")
        val ref = repository.workouts.value.first().exercicios.first()
        assertEquals(WorkoutExerciseRef("ex-rosca-direta", series = 4, repeticoes = "8-10", carga = null, descansoSegundos = 90), ref)
    }

    // --- Visitas e mensagens ---

    private val visits = listOf(
        Visit("1", "2026-12-01", 18 * 60, 19 * 60 + 15, "João Silva", "Aumentou a carga"),
        Visit("2", "2026-12-15", 7 * 60, null, "Maria", ""),
        Visit("3", "2027-01-02", 18 * 60, 19 * 60, "joao", "")
    )

    @Test
    fun visitsAreKeptNewestFirstAndSurviveRestart() {
        visits.forEach(repository::saveVisit)
        repository.saveVisit(visits[1].copy(fim = 8 * 60))
        val reopened = FitTreinoRepository(app).visits.value
        assertEquals(listOf("3", "2", "1"), reopened.map { it.id })
        assertEquals(8 * 60, reopened[1].fim)
        repository.deleteVisit("3")
        repository.resetToDefaults()
        assertEquals(listOf("2", "1"), FitTreinoRepository(app).visits.value.map { it.id })
    }

    @Test
    fun visitFilterCombinesDatesAndReference() {
        fun ids(filter: VisitFilter) = visits.filter(filter::matches).map { it.id }
        assertEquals(listOf("1", "3"), ids(VisitFilter(referencia = " JOAO ")))
        assertEquals(listOf("1", "2"), ids(VisitFilter(de = "2026-12-01", ate = "2026-12-15")))
        assertEquals(listOf("3"), ids(VisitFilter(referencia = "joão", de = "2026-12-02")))
        assertEquals(listOf("1", "2", "3"), ids(VisitFilter()))
    }

    @Test
    fun visitsMessageIsReadableAndCanOmitNotes() {
        val filter = VisitFilter(referencia = "João", de = "2026-12-01", ate = "2026-12-31")
        val expected = """
            Visitas à academia
            Período: 01/12/2026 a 31/12/2026
            Referência: João
            1 visita · 1h15

            ter, 01/12/2026 · 18:00 às 19:15
            João Silva
            Obs.: Aumentou a carga
        """.trimIndent()
        assertEquals(expected, visitsMessage(visits.take(1), filter, includeNotes = true))
        assertFalse(visitsMessage(visits, VisitFilter(), includeNotes = false).contains("Aumentou"))
    }

    @Test
    fun backupCarriesVisitsAndOldBackupsKeepThem() {
        visits.forEach(repository::saveVisit)
        val json = JsonSerialization.fullBackupToJson(repository.exportFullBackup())
        val backup = JsonSerialization.parseFullBackup(json).getOrThrow()
        assertEquals(visits.toSet(), backup.visitas.toSet())

        repository.deleteVisit("1")
        repository.importFullBackup(backup, replaceAll = false)
        assertEquals(3, repository.visits.value.size)

        val old = JsonSerialization.parseFullBackup("""{"exercicios":[],"treinos":[]}""").getOrThrow()
        repository.importFullBackup(old, replaceAll = false)
        assertEquals(3, repository.visits.value.size)
    }

    @Test
    fun unreadableVisitDoesNotDiscardTheOthers() {
        prefs.edit().putString("key_visits_json", """[{"id":"x","data":"2026-02-30","inicio":10},
            {"id":"y","data":"2026-02-20","inicio":600,"fim":500}]""").commit()
        assertEquals(listOf(Visit("y", "2026-02-20", 600)), FitTreinoRepository(app).visits.value)
    }

    @Test
    fun workoutInstructionsDoNotContainTheCode() {
        val pkg = repository.createSharePackage("treino-a-peito-triceps")!!
        val text = workoutInstructions(pkg)
        assertTrue(text.contains("copie a próxima mensagem"))
        assertTrue(JsonSerialization.parseSharePackage(text).isFailure)
    }

    // --- Cargas ---

    private fun loadVisit(id: String, date: String, reference: String, vararg sets: SetLog) =
        Visit(id, date, 600, referencia = reference, treinoId = "t", treinoNome = "Treino A",
            cargas = listOf(ExerciseLog("ex-supino-reto", "Supino", sets.toList())))

    @Test
    fun loadsSurviveRestartAndBackup() {
        val visit = loadVisit("1", "2026-12-01", "João", SetLog(10, 50.0), SetLog(8, null), SetLog(null, 52.5))
        repository.saveVisit(visit)
        assertEquals(visit, FitTreinoRepository(app).visits.value.single())
        val json = JsonSerialization.fullBackupToJson(repository.exportFullBackup())
        assertEquals(visit, JsonSerialization.parseFullBackup(json).getOrThrow().visitas.single())
    }

    @Test
    fun progressMetricsUseOnlyWhatWasLogged() {
        val log = ExerciseLog("a", "A", listOf(SetLog(10, 60.0), SetLog(1, 75.0), SetLog(20, 40.0), SetLog(5, null)))
        assertEquals(75.0, log.valueOf(ProgressMetric.CARGA)!!, 0.001)
        assertEquals(80.0, log.valueOf(ProgressMetric.UM_RM)!!, 0.001)
        assertEquals(600.0 + 75 + 800, log.valueOf(ProgressMetric.VOLUME)!!, 0.001)
        assertEquals(20.0, log.valueOf(ProgressMetric.REPETICOES)!!, 0.001)
        val bodyweight = ExerciseLog("a", "A", listOf(SetLog(12)))
        assertNull(bodyweight.valueOf(ProgressMetric.CARGA))
        assertNull(bodyweight.valueOf(ProgressMetric.VOLUME))
    }

    @Test
    fun progressGoesFromOldestToNewest() {
        val visits = listOf(
            loadVisit("2", "2027-01-05", "", SetLog(8, 55.0)),
            loadVisit("1", "2026-12-01", "", SetLog(8, 50.0))
        )
        assertEquals(listOf(50.0, 55.0), progressOf(visits, "ex-supino-reto", ProgressMetric.CARGA).map { it.value })
    }

    @Test
    fun suggestionNeverComesFromAnotherReference() {
        val ref = WorkoutExerciseRef("ex-supino-reto", repeticoes = "8-10", carga = 40.0)
        val visits = listOf(
            loadVisit("1", "2026-12-01", "João", SetLog(10, 50.0)),
            loadVisit("2", "2026-12-10", "Maria", SetLog(10, 20.0)),
            loadVisit("3", "2026-12-30", "João", SetLog(10, 90.0))
        )
        fun suggestion(reference: String) =
            suggestLoads("ex-supino-reto", ref, visits, Visit("novo", "2026-12-20", 600, referencia = reference))!!
        assertEquals(50.0, suggestion("joao").setAt(3).carga!!, 0.0)
        assertEquals(20.0, suggestion("Maria").setAt(0).carga!!, 0.0)
        assertEquals(SetLog(8, 40.0), suggestion("Pedro").setAt(0))
        assertEquals("8-10", suggestion("Pedro").repsText(0))
    }

    @Test
    fun changingTheWorkoutKeepsWhatWasTyped() {
        val vm = FitTreinoViewModel(app)
        val (a, b) = vm.repository.workouts.value
        vm.openCreateVisit()
        vm.setVisitWorkout(a)
        assertEquals(a.exercicios.first().series, vm.visitLogDraft.value.exercicios.first().sets.size)
        vm.updateVisitSet(0, 1, SetDraft("8", "52,5"))
        vm.setVisitWorkout(b)
        vm.saveVisit(Visit("v", "2026-12-01", 600))
        val saved = vm.repository.visits.value.single()
        assertEquals(b.nome, saved.treinoNome)
        assertEquals(listOf(ExerciseLog("ex-supino-reto", "Supino Reto com Barra", listOf(SetLog(8, 52.5)))), saved.cargas)
    }

    @Test
    fun chartTicksCoverTheData() {
        listOf(50.0 to 52.5, 50.0 to 50.0, 0.0 to 0.0, 3.0 to 4870.0, 12.0 to 13.0).forEach { (min, max) ->
            val ticks = niceTicks(min, max)
            assertTrue("$min..$max -> $ticks", ticks.first() <= min + 1e-6 && ticks.last() >= max - 1e-6 && ticks.size in 2..7)
        }
    }

    // --- ViewModel ---

    @Test
    fun themeChoiceSurvivesRestart() {
        FitTreinoViewModel(app).setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, FitTreinoViewModel(app).themeMode.value)
    }

    @Test
    fun uncheckingAnExerciseInThePickerRemovesIt() {
        val vm = FitTreinoViewModel(app)
        vm.openEditWorkout(vm.repository.workouts.value.first())
        val custom = vm.editorWorkoutRefs.value.first()

        vm.setWorkoutExercises(setOf("ex-rosca-direta", custom.exercicioId))

        assertEquals(listOf(custom, WorkoutExerciseRef("ex-rosca-direta")), vm.editorWorkoutRefs.value)
    }
}
