package com.example

import android.app.Application
import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.ConflictAction
import com.example.data.FitTreinoRepository
import com.example.data.InitialData
import com.example.data.JsonSerialization
import com.example.model.Exercise
import com.example.model.FullBackupPackage
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSharePackage
import com.example.ui.FitTreinoViewModel
import com.example.ui.theme.ThemeMode
import com.example.util.QrCodeHelper
import com.example.util.formatCarga
import com.example.util.parseCarga
import com.google.zxing.BinaryBitmap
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
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** Regressões de estabilidade: dados corrompidos, importação, QR Code e cronômetro. */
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

            val pixels = IntArray(bitmap!!.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)))
            assertEquals(code, decoded.text)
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

    // --- ViewModel ---

    private fun advance(ms: Long) = ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)

    @Test
    fun restTimerCountsDownAndNeverGoesNegative() {
        val vm = FitTreinoViewModel(app)
        vm.startRestTimer(20)
        advance(5_000)
        assertEquals(15, vm.restSecondsRemaining.value)

        vm.addRestTime(-15)
        advance(3_000)
        assertEquals(0, vm.restSecondsRemaining.value)
        assertFalse(vm.isRestTimerActive.value)
    }

    @Test
    fun resumingTwiceDoesNotSpeedUpTheTimer() {
        val vm = FitTreinoViewModel(app)
        vm.startRestTimer(60)
        advance(10_000)
        vm.pauseRestTimer()
        advance(10_000)
        assertEquals(50, vm.restSecondsRemaining.value)

        vm.resumeRestTimer()
        vm.resumeRestTimer()
        advance(10_000)
        assertEquals(40, vm.restSecondsRemaining.value)
    }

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
