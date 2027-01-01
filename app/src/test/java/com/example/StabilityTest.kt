package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.ConflictAction
import com.example.data.ExerciseCatalog
import com.example.data.FitTreinoRepository
import com.example.data.InitialData
import com.example.data.JsonSerialization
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
import com.example.model.VisitFilter
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.WorkoutSession
import com.example.model.WorkoutSharePackage
import com.example.model.comboPositions
import com.example.model.toggleComboWithNext
import com.example.model.withCleanCombos
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ExerciseFigures
import com.example.ui.components.niceTicks
import com.example.ui.theme.ThemeMode
import com.example.util.ProgressMetric
import com.example.util.QrCodeHelper
import com.example.util.ReportPeriod
import com.example.util.SheetSize
import com.example.util.cargaLabel
import com.example.util.completeReference
import com.example.util.evaluationMessage
import com.example.util.formatCarga
import com.example.util.intervalLabel
import com.example.util.knownReferences
import com.example.util.label
import com.example.util.matching
import com.example.util.monthCells
import com.example.util.monthLabel
import com.example.util.mostSimilarTo
import com.example.util.namesLookAlike
import com.example.util.needsBackup
import com.example.util.normalizedForSearch
import com.example.util.parseCarga
import com.example.util.progressOf
import com.example.util.referenceSuggestions
import com.example.util.repsLabel
import com.example.util.sessionMessage
import com.example.util.setsWithoutKg
import com.example.util.sheetPageCount
import com.example.util.shiftMonth
import com.example.util.toMessage
import com.example.util.trainingReport
import com.example.util.valueOf
import com.example.util.visitsMessage
import com.example.util.workoutInstructions
import com.example.util.writeImage
import com.example.util.writeWorkoutSheet
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.io.ByteArrayOutputStream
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
import org.robolectric.annotation.GraphicsMode

/** Regressões de estabilidade: dados corrompidos, importação, QR Code e migração. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StabilityTest {

    private lateinit var app: Application
    private lateinit var repository: FitTreinoRepository

    private val prefs get() = app.getSharedPreferences("fittreino_storage", Context.MODE_PRIVATE)

    @Before
    fun setup() {
        forgetFileProviderPaths()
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
            val seenByCamera = (1024 downTo 560 step 29).any { size ->
                decode(Bitmap.createScaledBitmap(bitmap, size, size, true)) == code
            }
            assertTrue("QR Code ilegível em ${workout.nome}", seenByCamera)
        }
    }

    /** O arquivo .json que versões anteriores salvavam, que precisa continuar abrindo. */
    private fun workoutFile(pkg: WorkoutSharePackage): String =
        java.util.zip.GZIPInputStream(Base64.decode(JsonSerialization.sharePackageToBase64(pkg), Base64.DEFAULT).inputStream())
            .use { it.readBytes().decodeToString() }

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
        val legacy = Base64.encodeToString(workoutFile(pkg).toByteArray(), Base64.NO_WRAP)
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
        val workoutFile = workoutFile(repository.createSharePackage("treino-a-peito-triceps")!!)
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
    fun replacingWithADifferentExerciseDoesNotCarryItsWeightOver() {
        val library = repository.exercises.value.associateBy { it.id }
        repository.replaceExercise(library.getValue("ex-supino-reto"), library.getValue("ex-rosca-direta"), sameMovement = false, deleteOld = true)
        val ref = repository.workouts.value.first().exercicios.first()
        assertEquals(WorkoutExerciseRef("ex-rosca-direta", series = 4, repeticoes = "8-10", carga = null, descansoSegundos = 90), ref)
    }

    @Test
    fun replacingWithTheSameExerciseUpdatesEveryScreen() {
        val prefs = app.getSharedPreferences("fittreino_storage", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val mine = Exercise("meu", "Crucifixo reto na maquina", MuscleGroup.PEITO, "Máquina", "Do meu jeito")
        prefs.edit().putString("key_exercises_json", org.json.JSONArray(listOf(JsonSerialization.exerciseToJson(mine))).toString()).commit()
        val repo = FitTreinoRepository(app)
        val ref = WorkoutExerciseRef("meu", 4, "12", 35.0, 75, "Do meu jeito", LoadUnit(true, 5.0))
        val workout = Workout("w", "Meu treino", exercicios = listOf(ref))
        repo.addWorkout(workout)
        repo.setActiveWorkout(ActiveWorkout.from(workout, repo.exercises.value, "2026-12-01", 600))
        repo.finishActiveWorkout()
        repo.setActiveWorkout(ActiveWorkout.from(workout, repo.exercises.value, "2026-12-03", 600))
        // O aluno tem o mesmo exercício com outro ID
        val received = WorkoutSession("s", "x", "Do aluno", "2026-12-02", 600, listOf(ExerciseLog("outro", "Crucifixo Reto na Máquina", listOf(SetLog(10, 5.0)))))
        repo.saveVisit(Visit("v", "2026-12-02", 600, referencia = "João", treino = received))

        val new = repo.replacementsFor(mine).mostSimilarTo(mine).first()
        assertEquals("lib-crucifixo-reto-na-maquina", new.id)
        assertEquals(FitTreinoRepository.ExerciseUsage(1, 1, 1), repo.usageOf(mine))
        repo.replaceExercise(mine, new, sameMovement = true, deleteOld = true)

        listOf(repo, FitTreinoRepository(app)).forEach { r ->
            assertTrue(r.exercises.value.none { it.id == "meu" })
            assertEquals(1, r.exercises.value.count { it.id == new.id })
            assertEquals(ref.copy(exercicioId = new.id, observacoes = null), r.workouts.value.single { it.id == "w" }.exercicios.single())
            val log = r.sessions.value.single().exercicios.single()
            assertEquals(new.id to new.nome, log.exercicioId to log.nome)
            assertEquals(1, progressOf(r.sessions.value, new.id, ProgressMetric.CARGA).size)
            assertEquals(new.id, r.visits.value.single().treino!!.exercicios.single().exercicioId)
            assertEquals(new.id, r.activeWorkout.value!!.exercicios.single().exercicioId)
        }
    }

    @Test
    fun catalogUpdateBringsOnlyWhatIsNew() {
        val prefs = app.getSharedPreferences("fittreino_storage", Context.MODE_PRIVATE)
        val old = ExerciseCatalog.exercises - ExerciseCatalog.addedAfter(1).toSet()
        // A pessoa já tinha excluído o primeiro
        prefs.edit().clear().putInt("catalog_version", 1)
            .putString("key_exercises_json", org.json.JSONArray(old.drop(1).map(JsonSerialization::exerciseToJson)).toString()).commit()
        val updated = FitTreinoRepository(app).exercises.value
        assertEquals(old.drop(1) + ExerciseCatalog.addedAfter(1), updated)
        assertTrue(updated.any { it.nome == "Crucifixo Reto na Máquina" })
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
    fun visitsMessageFollowsTheAgreedFormat() {
        val two = listOf(
            Visit("b", "2026-12-08", 1110, referencia = "João Silva"),
            Visit("a", "2026-12-01", 1080, 1155, "João Silva", "Aumentou a carga")
        )
        val filter = VisitFilter(referencia = "João")
        assertEquals(
            """
            Treino com 2 visitas
            Referência: João Silva
            Data 01/12/2026, início 18:00
            Aumentou a carga
            Data 08/12/2026, início 18:30
            """.trimIndent(),
            visitsMessage(two, filter, includeNotes = true)
        )
        assertFalse(visitsMessage(two, filter, includeNotes = false).contains("Aumentou"))

        // O filtro encontra pessoas diferentes: cada visita diz a sua
        val mixed = visitsMessage(two + Visit("c", "2026-12-09", 600, referencia = "Joana, perna"), VisitFilter("jo"), includeNotes = false)
        assertTrue(mixed, "Referência: jo\n" in mixed && "Data 09/12/2026, início 10:00 (Joana, perna)" in mixed)
    }

    @Test
    fun visitsWithoutReferenceFilterAreGroupedAlphabetically() {
        val all = listOf(
            Visit("1", "2026-12-08", 1110, referencia = "joão"),
            Visit("2", "2026-12-01", 1080, 1155, "João, Perna", "Aumentou\n a carga"),
            Visit("3", "2026-12-02", 480, referencia = "Ágata"),
            Visit("4", "2026-12-03", 540, observacao = "Avulso")
        )
        // Só o intervalo de datas não conta como filtro de referência
        assertEquals(
            """
            Referência: Ágata
            Número de visitas: 1
            02/12/2026, início em 08:00

            Referência: João
            Número de visitas: 2
            01/12/2026, início em 18:00, Aumentou a carga
            08/12/2026, início em 18:30

            Referência: Perna
            Número de visitas: 1
            01/12/2026, início em 18:00, Aumentou a carga

            Referência: não informada
            Número de visitas: 1
            03/12/2026, início em 09:00, Avulso
            """.trimIndent(),
            visitsMessage(all, VisitFilter(de = "2026-12-01", ate = "2026-12-31"), includeNotes = true)
        )
        assertFalse(visitsMessage(all, VisitFilter(), includeNotes = false).contains("Aumentou"))
    }

    @Test
    fun referencesAreSuggestedAndCompleted() {
        val known = knownReferences(listOf("Maria", "João, perna", "joao", "Ana Maria").mapIndexed { i, r -> Visit("$i", "2026-12-01", i, referencia = r) })
        assertEquals(listOf("Ana Maria", "João", "Maria", "perna"), known)
        assertEquals(known, referenceSuggestions(known, ""))
        assertEquals(listOf("Maria", "Ana Maria"), referenceSuggestions(known, "mar"))
        assertEquals(listOf("Ana Maria", "Maria", "perna"), referenceSuggestions(known, "joao, "))
        assertEquals("João, ", completeReference("jo", "João"))
        assertEquals("João, perna, ", completeReference("João, p", "perna"))
        assertTrue(VisitFilter("perna, joao").matches(Visit("x", "2026-12-01", 0, referencia = "João, Perna")))
        assertFalse(VisitFilter("perna, ana").matches(Visit("x", "2026-12-01", 0, referencia = "João, Perna")))
    }

    // --- Ficha em imagem e treino enviado ao personal ---

    @Test
    fun workoutSheetFitsHalfOrWholePageAndIsSharedAsJpeg() {
        val pkg = FitTreinoRepository(app).createSharePackage("treino-a-peito-triceps")!!
        assertEquals(SheetSize.MEIA, SheetSize.suggestedFor(pkg.treino.exercicios.size))
        assertEquals(SheetSize.INTEIRA, SheetSize.suggestedFor(SheetSize.MEIA.rowsPerPage + 1))
        val long = pkg.copy(treino = pkg.treino.copy(exercicios = List(SheetSize.INTEIRA.rowsPerPage + 1) { pkg.treino.exercicios[0] }))
        assertEquals(2, sheetPageCount(long, SheetSize.INTEIRA))

        assertEquals(2, writeWorkoutSheet(app, long, SheetSize.INTEIRA).size)
        val uri = writeWorkoutSheet(app, pkg, SheetSize.MEIA).single()
        assertEquals("image/jpeg", app.contentResolver.getType(uri))
        val bytes = app.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        assertEquals(0xFF.toByte() to 0xD8.toByte(), bytes[0] to bytes[1])
    }

    @Test
    fun performedWorkoutSurvivesTheMessageAndTheBackup() {
        val done = session("s", "2026-12-05").copy(
            exercicios = listOf(ExerciseLog("a", "Máquina", listOf(SetLog(10, 5.0), SetLog(8)), LoadUnit(true, 5.0)))
        )
        val message = sessionMessage(done)
        assertEquals(done, JsonSerialization.parseSession(message).getOrThrow())
        assertEquals(done, JsonSerialization.parseSession(JsonSerialization.sessionToBase64(done)).getOrThrow())
        assertTrue(JsonSerialization.parseSession("oi").isFailure)
        assertTrue(JsonSerialization.parseSharePackage(message).isFailure)
        val visit = Visit("v", "2026-12-05", 600, referencia = "João", treino = done)
        assertEquals(visit, JsonSerialization.visitFromJson(JsonSerialization.visitToJson(visit)))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun qrCodeIsALinkToTheAppAndIsReadFromAPhoto() {
        val pkg = FitTreinoRepository(app).createSharePackage("treino-a-peito-triceps")!!
        val link = QrCodeHelper.linkFor(JsonSerialization.sharePackageToBase64(pkg))
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)
        assertEquals(MainActivity::class.java.name, app.packageManager.resolveActivity(intent, 0)?.activityInfo?.name)
        assertEquals(pkg.treino, JsonSerialization.parseSharePackage(link).getOrThrow().treino)

        // Foto inclinada, com o código ocupando só uma parte
        val photo = Bitmap.createBitmap(3000, 4000, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        canvas.drawColor(Color.rgb(70, 75, 90))
        canvas.rotate(12f, 1500f, 2000f)
        canvas.drawBitmap(QrCodeHelper.generateQrBitmap(link)!!, null, Rect(600, 1100, 2400, 2900), Paint(Paint.FILTER_BITMAP_FLAG))
        val bytes = ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
        assertEquals(link, QrCodeHelper.readQrCode { bytes.inputStream() })

        val blank = ByteArrayOutputStream().also { Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertNull(QrCodeHelper.readQrCode { blank.toByteArray().inputStream() })
        assertNull(QrCodeHelper.readQrCode { "texto".byteInputStream() })
    }

    // --- Peso em unidades da máquina ---

    private val sets = listOf(SetLog(10, 5.0), SetLog(8, 6.0))

    @Test
    fun unitsOnlyCountAsKilosWhenThereIsAnEstimate() {
        val unknown = ExerciseLog("a", "A", sets, LoadUnit(true))
        assertNull(unknown.valueOf(ProgressMetric.CARGA))
        assertNull(unknown.valueOf(ProgressMetric.UM_RM))
        assertNull(unknown.valueOf(ProgressMetric.VOLUME))
        assertEquals(6.0, unknown.valueOf(ProgressMetric.UNIDADES)!!, 0.0)
        assertEquals("10×5 un., 8×6 un.", unknown.label())
        assertEquals(2, unknown.setsWithoutKg())

        val estimated = unknown.copy(unidade = LoadUnit(true, 7.5))
        assertEquals(45.0, estimated.valueOf(ProgressMetric.CARGA)!!, 0.001)
        assertEquals(98 * 7.5, estimated.valueOf(ProgressMetric.VOLUME)!!, 0.001)
        assertEquals("10×5 un., 8×6 un. (1 un. ≈ 7,5 kg)", estimated.label())
        assertEquals(0, estimated.setsWithoutKg())
        assertNull(estimated.copy(unidade = LoadUnit()).valueOf(ProgressMetric.UNIDADES))
    }

    @Test
    fun reportKeepsUnitsApartFromKilos() {
        fun day(id: String, load: Double) = session(id, "2026-12-0$id").copy(
            exercicios = listOf(
                ExerciseLog("a", "Máquina", listOf(SetLog(10, load)), LoadUnit(true)),
                ExerciseLog("b", "Barra", listOf(SetLog(10, 50.0)))
            )
        )
        val report = trainingReport(listOf(day("1", 5.0), day("2", 6.0)))!!
        assertEquals("5 → 6 un.", report.evolution.first { it.nome == "Máquina" }.valueLabel)
        assertEquals(1000.0, report.volume, 0.0)
        assertEquals(2, report.setsWithoutKg)
    }

    @Test
    fun chosenUnitIsKeptInThePlanInTheHistoryAndInTheFiles() {
        val vm = FitTreinoViewModel(app)
        val unit = LoadUnit(true, 5.0)
        vm.startWorkout(vm.repository.workouts.value.first())
        // Trocar a unidade sem mudar os números também vale para o próximo treino
        vm.updateActiveExercise(0) { it.copy(unidade = unit) }
        assertEquals(unit, FitTreinoRepository(app).activeWorkout.value!!.exercicios[0].unidade)
        vm.finishActiveWorkout()

        val reopened = FitTreinoRepository(app)
        val workout = reopened.workouts.value.first()
        assertEquals(unit, workout.exercicios[0].unidade)
        assertEquals("8-10", workout.exercicios[0].repeticoes)
        assertEquals(LoadUnit(), workout.exercicios[1].unidade)
        assertEquals(unit, reopened.sessions.value.single().exercicios[0].unidade)
        val code = JsonSerialization.sharePackageToBase64(reopened.createSharePackage(workout.id)!!)
        assertEquals(workout, JsonSerialization.parseSharePackage(code).getOrThrow().treino)
    }

    @Test
    fun everyLibraryExerciseHasAFigureAndCreatedOnesDoNot() {
        InitialData.getDefaultExercises().forEach { exercise ->
            val figure = ExerciseFigures.find(app, exercise.id)
            assertNotNull(exercise.nome, figure)
            assertTrue(exercise.nome, figure!!.size in 1..2)
            figure.flatten().forEach { shape ->
                assertTrue(exercise.nome, shape.kind in "LCR" && shape.color in "IFEDAH")
                assertTrue(exercise.nome, shape.v.size in if (shape.kind == 'L') 5..6 else if (shape.kind == 'C') 3..3 else 5..5)
            }
        }
        assertNull(ExerciseFigures.find(app, Exercise(nome = "Meu", grupoMuscular = MuscleGroup.PEITO).id))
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

    // --- Catálogo ---

    @Test
    fun catalogIsCompleteAndHasNoDuplicates() {
        val all = InitialData.getDefaultExercises()
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.nome.normalizedForSearch() }.toSet().size)
        assertTrue(all.all { it.nome.isNotBlank() && it.maquina.isNotBlank() && it.observacoes.isNotBlank() })
        MuscleGroup.entries.filter { it != MuscleGroup.OUTRO }.forEach { group -> assertTrue(all.count { it.grupoMuscular == group } >= 15) }
    }

    @Test
    fun existingUsersReceiveTheCatalogOnce() {
        val mine = Exercise("meu", "flexao de braco", MuscleGroup.PEITO, "Chão", "Do meu jeito")
        val prefs = app.getSharedPreferences("fittreino_storage", android.content.Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putString("key_exercises_json", org.json.JSONArray(listOf(JsonSerialization.exerciseToJson(mine))).toString())
            .commit()

        val updated = FitTreinoRepository(app)
        assertEquals(mine, updated.exercises.value.first())
        assertEquals(ExerciseCatalog.exercises.size, updated.exercises.value.size)
        assertTrue(updated.exercises.value.none { it.id == "ex-supino-reto" })

        val removed = updated.exercises.value.last()
        updated.deleteExercise(removed.id)
        assertEquals(updated.exercises.value, FitTreinoRepository(app).exercises.value)
        assertTrue(FitTreinoRepository(app).exercises.value.none { it.id == removed.id })
    }

    @Test
    fun searchIgnoresAccentsAndReadsTheExplanation() {
        val all = InitialData.getDefaultExercises()
        assertTrue(all.matching("triceps").any { it.nome == "Tríceps Testa com Barra W" })
        assertTrue(all.matching("GLUTEOS").any { it.nome == "Cadeira Abdutora" })
        assertTrue(all.matching("calistenia").all { it.grupoMuscular == MuscleGroup.CALISTENIA })
    }

    // --- Treino em andamento e evolução ---

    private fun session(id: String, date: String, vararg sets: SetLog) =
        WorkoutSession(id, "t", "Treino A", date, 600, listOf(ExerciseLog("ex-supino-reto", "Supino", sets.toList())))

    private fun FitTreinoViewModel.typeSet(exercise: Int, set: Int, reps: String, carga: String) =
        updateActiveExercise(exercise) { it.copy(sets = it.sets.mapIndexed { i, old -> if (i == set) SetDraft(reps, carga) else old }) }

    @Test
    fun startedWorkoutComesPrefilledAndSurvivesRestart() {
        val vm = FitTreinoViewModel(app)
        val workout = vm.repository.workouts.value.first()
        vm.startWorkout(workout)
        val first = vm.repository.activeWorkout.value!!.exercicios.first()
        assertEquals(workout.exercicios.first().series, first.sets.size)
        assertTrue(first.sets.all { it.carga == "50" && it.reps.isNotEmpty() })
        vm.typeSet(0, 1, "7", "52,")
        assertEquals(vm.repository.activeWorkout.value, FitTreinoRepository(app).activeWorkout.value)
    }

    @Test
    fun finishingUpdatesThePlanWithTheLastSetOnly() {
        val vm = FitTreinoViewModel(app)
        val before = vm.repository.workouts.value.first()
        val last = before.exercicios[0].series - 1
        vm.startWorkout(before)
        vm.typeSet(0, 0, "12", "45")
        vm.typeSet(0, last, "8", "55,5")
        // Mudou só o peso: as repetições da última série também valem
        val planned = vm.repository.activeWorkout.value!!.exercicios[1].planned
        vm.typeSet(1, before.exercicios[1].series - 1, planned.reps, "99")
        // Mudar só a primeira série, ou pular o exercício, não altera o treino
        vm.typeSet(2, 0, "1", "1")
        vm.updateActiveExercise(3) { it.copy(skipped = true) }
        vm.finishActiveWorkout()

        val after = vm.repository.workouts.value.first()
        assertEquals("8", after.exercicios[0].repeticoes)
        assertEquals(55.5, after.exercicios[0].carga!!, 0.0)
        assertEquals(before.exercicios[1].copy(carga = 99.0, repeticoes = planned.reps), after.exercicios[1])
        assertEquals(before.exercicios.drop(2), after.exercicios.drop(2))

        assertNull(FitTreinoRepository(app).activeWorkout.value)
        val saved = FitTreinoRepository(app).sessions.value.single()
        assertEquals(SetLog(12, 45.0), saved.exercicios[0].series.first())
        assertTrue(saved.exercicios.none { it.exercicioId == before.exercicios[3].exercicioId })
    }

    @Test
    fun timedExercisesKeepTheirUnit() {
        fun next(planned: String): String {
            val ref = WorkoutExerciseRef("ex-prancha-abdominal", series = 1, repeticoes = planned)
            val workout = Workout("w", "Treino", exercicios = listOf(ref))
            val active = ActiveWorkout.from(workout, InitialData.getDefaultExercises(), "2026-12-01", 600)
                .updateExercise(0) { it.copy(sets = listOf(SetDraft("50", ""))) }
            return active.nextPlan(workout).exercicios.single().repeticoes
        }
        assertEquals("50s", next("45s"))
        assertEquals("50 min", next("20 min"))
        assertEquals("50", next("10-12"))
    }

    @Test
    fun erasedSetsAreNotRecorded() {
        val vm = FitTreinoViewModel(app)
        val workout = vm.repository.workouts.value.first()
        vm.startWorkout(workout)
        vm.typeSet(0, 0, "9", "60")
        (1 until workout.exercicios[0].series).forEach { vm.typeSet(0, it, "", "") }
        vm.finishActiveWorkout()
        assertEquals(listOf(SetLog(9, 60.0)), vm.repository.sessions.value.single().exercicios[0].series)
        assertEquals(60.0, vm.repository.workouts.value.first().exercicios[0].carga!!, 0.0)
    }

    @Test
    fun workoutWithNothingDoneIsNotFinished() {
        val vm = FitTreinoViewModel(app)
        vm.startWorkout(vm.repository.workouts.value.first())
        vm.repository.activeWorkout.value!!.exercicios.indices.forEach { i -> vm.updateActiveExercise(i) { it.copy(skipped = true) } }
        vm.finishActiveWorkout()
        assertTrue(vm.repository.sessions.value.isEmpty())
        assertNotNull(vm.repository.activeWorkout.value)
    }

    @Test
    fun sessionsGoThroughTheBackup() {
        val saved = session("1", "2026-12-01", SetLog(10, 50.0), SetLog(8, null), SetLog(null, 52.5))
        val backup = repository.exportFullBackup().copy(registros = listOf(saved))
        val parsed = JsonSerialization.parseFullBackup(JsonSerialization.fullBackupToJson(backup)).getOrThrow()
        assertEquals(listOf(saved), parsed.registros)
        repository.importFullBackup(parsed, replaceAll = false)
        repository.importFullBackup(parsed, replaceAll = false)
        assertEquals(listOf(saved), FitTreinoRepository(app).sessions.value)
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
        val sessions = listOf(session("2", "2027-01-05", SetLog(8, 55.0)), session("1", "2026-12-01", SetLog(8, 50.0)))
        assertEquals(listOf(50.0, 55.0), progressOf(sessions, "ex-supino-reto", ProgressMetric.CARGA).map { it.value })
    }

    @Test
    fun reportMessageShowsEvolutionAndEachWorkout() {
        val sessions = listOf(session("2", "2026-12-08", SetLog(8, 55.0)), session("1", "2026-12-01", SetLog(8, 50.0), SetLog(7, 50.0)))
        val report = trainingReport(sessions, mapOf("ex-supino-reto" to "Supino Reto"))!!
        assertEquals(
            """
            Histórico de treinos
            Treino: Treino A
            Período: 01/12/2026 a 08/12/2026
            2 treinos feitos

            Evolução
            Supino Reto: 50 → 55 kg (+5 kg)

            Treinos feitos
            Data 01/12/2026, início 10:00
            Supino Reto: 8×50 kg, 7×50 kg

            Data 08/12/2026, início 10:00
            Supino Reto: 8×55 kg
            """.trimIndent(),
            report.toMessage()
        )
        // Mensagem grande demais perde os treinos mais antigos e avisa
        val short = report.toMessage(maxChars = 260)
        assertTrue(short, "1 treino mais antigo não coube" in short && "8×55" in short && "7×50" !in short)

        assertNull(trainingReport(emptyList()))
        assertEquals(listOf("2"), ReportPeriod.MES.filter(sessions, today = "2027-01-06").map { it.id })
    }

    @Test
    fun reportImageCanBeOpenedByOtherApps() {
        val single = trainingReport(listOf(session("1", "2026-12-01", SetLog(12, null))))!!
        val uri = single.writeImage(app)
        assertEquals("content", uri.scheme)
        assertEquals("image/png", app.contentResolver.getType(uri))
        val bytes = app.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        assertTrue(bytes.isNotEmpty())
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

    @Test
    fun combinedExercisesStayTogetherWhenMovedAndAreSharedAndSaved() {
        fun refs(vararg ids: String) = ids.map { WorkoutExerciseRef(it) }
        fun List<WorkoutExerciseRef>.sizes() = comboPositions().map { it?.size ?: 1 }

        val pair = refs("a", "b", "c", "d").toggleComboWithNext(0)
        assertEquals(listOf(2, 2, 1, 1), pair.sizes())
        assertEquals("sem", pair[0].intervalLabel(pair.comboPositions()[0]))
        assertEquals("60s", pair[1].intervalLabel(pair.comboPositions()[1]))
        val trio = pair.toggleComboWithNext(1)
        assertEquals(listOf(3, 3, 3, 1), trio.sizes())
        assertEquals(listOf(1, 2, 2, 1), trio.toggleComboWithNext(0).sizes())
        assertEquals(listOf(4, 4, 4, 4), pair.toggleComboWithNext(2).toggleComboWithNext(1).sizes())
        // Passar outro exercício pelo meio separa só enquanto ele está ali
        val crossing = listOf(pair[0], pair[2], pair[1], pair[3])
        assertEquals(listOf(1, 1, 1, 1), crossing.sizes())
        assertEquals(listOf(1, 2, 2, 1), listOf(pair[2], pair[0], pair[1], pair[3]).sizes())
        assertTrue(crossing.withCleanCombos().all { it.combo == null })

        val workout = repository.workouts.value.first()
        repository.updateWorkout(workout.copy(exercicios = workout.exercicios.toggleComboWithNext(0)))
        assertEquals(listOf(2, 2, 1, 1, 1, 1), FitTreinoRepository(app).workouts.value.first().exercicios.sizes())
        val code = JsonSerialization.sharePackageToBase64(repository.createSharePackage(workout.id)!!)
        assertEquals(2, JsonSerialization.parseSharePackage(code).getOrThrow().treino.exercicios.sizes().first())
    }

    @Test
    fun cardioIsLoggedInMinutesAndDistance() {
        val treadmill = repository.exercises.value.first { it.nome == "Caminhada na Esteira" }
        val ref = WorkoutExerciseRef.forExercise(treadmill)
        assertEquals("20 min", ref.repsLabel())
        assertEquals("–", cargaLabel(ref.carga, ref.unidade))
        repository.addWorkout(Workout("cardio", "Cardio", exercicios = listOf(ref)))

        repository.setActiveWorkout(
            ActiveWorkout.from(repository.workouts.value.last(), repository.exercises.value, "2026-12-01", 600)
                .updateExercise(0) { it.copy(sets = listOf(SetDraft("30", "4,5"))) }
        )
        repository.finishActiveWorkout()
        val reopened = FitTreinoRepository(app)
        val log = reopened.sessions.value.single().exercicios.single()
        assertEquals("30 min · 4,5 km", log.label())
        assertEquals(30.0, log.valueOf(ProgressMetric.MINUTOS)!!, 0.0)
        assertEquals(4.5, log.valueOf(ProgressMetric.DISTANCIA)!!, 0.0)
        // Quilômetro não pode entrar na conta de quilos
        listOf(ProgressMetric.CARGA, ProgressMetric.VOLUME, ProgressMetric.UM_RM, ProgressMetric.REPETICOES, ProgressMetric.UNIDADES)
            .forEach { assertNull(log.valueOf(it)) }
        val next = reopened.workouts.value.last().exercicios.single()
        assertEquals("30 min", next.repsLabel())
        assertEquals(4.5, next.carga!!, 0.0)
        assertEquals(ProgressMetric.MINUTOS, trainingReport(reopened.sessions.value)!!.evolution.single().metric)
    }

    @Test
    fun changingBetweenWeightAndDistanceDropsTheNumber() {
        val ref = WorkoutExerciseRef("a", carga = 50.0)
        assertEquals(WorkoutExerciseRef("a", repeticoes = "20", carga = null, unidade = LoadUnit.CARDIO), ref.withUnit(LoadUnit.CARDIO))
        assertEquals(50.0, ref.withUnit(LoadUnit(true)).carga!!, 0.0)
        assertNull(ref.withUnit(LoadUnit.CARDIO).copy(carga = 5.0).withUnit(LoadUnit()).carga)
    }

    @Test
    fun trainerEvaluationComesBackToTheStudentHistory() {
        val done = session("s1", "2026-12-01", SetLog(8, 50.0)).copy(observacao = "Dor no ombro")
        repository.saveSession(done)
        assertTrue("Dor no ombro" in sessionMessage(done))
        assertEquals(done, JsonSerialization.parseSession(sessionMessage(done)).getOrThrow())

        val message = evaluationMessage(done, "Boa! Suba para 55 kg.")
        assertTrue(message.contains("Boa! Suba para 55 kg."))
        val evaluation = JsonSerialization.parseEvaluation(message).getOrThrow()
        assertTrue(repository.saveEvaluation(evaluation))
        assertEquals(done.copy(avaliacao = "Boa! Suba para 55 kg."), FitTreinoRepository(app).sessions.value.single())
        assertFalse(repository.saveEvaluation(evaluation.copy(registroId = "outro")))
        // Um tipo não é confundido com o outro
        assertTrue(JsonSerialization.parseSession(message).isFailure)
        assertTrue(JsonSerialization.parseEvaluation(sessionMessage(done)).isFailure)
        assertTrue(JsonSerialization.parseSharePackage(message).isFailure)
    }

    @Test
    fun bodyRecordsSurviveRestartAndBackup() {
        val older = BodyRecord("1", "2026-11-01", mapOf(BodyMeasure.PESO to 82.5))
        val newer = BodyRecord("2", "2026-12-01", mapOf(BodyMeasure.PESO to 80.0, BodyMeasure.CINTURA to 90.0))
        repository.saveBodyRecord(newer)
        repository.saveBodyRecord(older)
        assertEquals(listOf(newer, older), FitTreinoRepository(app).bodyRecords.value)

        val backup = JsonSerialization.parseFullBackup(JsonSerialization.fullBackupToJson(repository.exportFullBackup())).getOrThrow()
        repository.deleteBodyRecord("1")
        repository.importFullBackup(backup, replaceAll = false)
        assertEquals(listOf(newer, older), repository.bodyRecords.value)
    }

    @Test
    fun calendarMonthsAreRight() {
        // 1/12/2026 é uma terça; 1/2/2026 é um domingo
        assertEquals(2, monthCells("2026-12").count { it == null })
        assertEquals("2026-12-31", monthCells("2026-12").last())
        assertEquals(0, monthCells("2026-02").count { it == null })
        assertEquals(29, monthCells("2028-02").filterNotNull().size)
        assertEquals("2027-01", shiftMonth("2026-12", 1))
        assertEquals("2025-12", shiftMonth("2026-01", -1))
        assertEquals("dezembro de 2026", monthLabel("2026-12"))
    }

    @Test
    fun backupIsRemindedOnlyWhenItMatters() {
        val dates = listOf("2026-12-01", "2026-12-10", "2026-12-20")
        assertTrue(needsBackup(dates, null, null, "2026-12-21"))
        assertFalse(needsBackup(dates.take(2), null, null, "2026-12-21"))
        assertFalse(needsBackup(dates, null, "2026-12-15", "2026-12-21"))
        assertTrue(needsBackup(dates, null, "2026-12-01", "2026-12-21"))
        assertFalse(needsBackup(dates, "2026-12-05", null, "2026-12-21"))
        assertTrue(needsBackup(dates, "2026-12-05", null, "2027-01-10"))
        // Nada novo desde o último
        assertFalse(needsBackup(dates, "2026-12-25", null, "2027-03-01"))
    }

    @Test
    fun onlySimilarNamesAreTreatedAsTheSameExercise() {
        assertTrue(namesLookAlike("Crucifixo máquina", "Crucifixo Reto na Máquina"))
        assertTrue(namesLookAlike("supino reto", "Supino Reto com Barra"))
        assertFalse(namesLookAlike("Supino Reto com Barra", "Rosca Direta com Barra W"))
        assertFalse(namesLookAlike("Remada Baixa", "Remada Curvada"))
    }
}
