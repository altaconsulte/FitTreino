package com.example

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.JsonSerialization
import com.example.model.Visit
import com.example.ui.BottomTab
import com.example.ui.FitTreinoViewModel
import com.example.util.QrCodeHelper
import com.example.util.todayIso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Percorre os fluxos principais na interface real. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class AppFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun tap(tag: String) = rule.onNodeWithTag(tag).performClick()

    private val viewModel get() = ViewModelProvider(rule.activity)[FitTreinoViewModel::class.java]

    // O AndroidX guarda o primeiro Application do processo, então os dados vazariam de um teste para outro
    @Before
    fun startFromDefaults() {
        forgetFileProviderPaths()
        rule.runOnUiThread {
            viewModel.repository.resetToDefaults()
            viewModel.repository.visits.value.forEach { viewModel.repository.deleteVisit(it.id) }
            viewModel.repository.sessions.value.forEach { viewModel.repository.deleteSession(it.id) }
            viewModel.repository.bodyRecords.value.forEach { viewModel.repository.deleteBodyRecord(it.id) }
            viewModel.repository.setActiveWorkout(null)
        }
    }

    @Test
    fun sharesTheHistoryAsTextAndAsImage() {
        tap("btn_start_workout_treino-a-peito-triceps")
        tap("btn_finish_active")
        tap("btn_confirm_finish")

        fun sharedType(): String? {
            val chooser = shadowOf(rule.activity).nextStartedActivity ?: return null
            @Suppress("DEPRECATION")
            return chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.type
        }
        tap("btn_share_progress")
        tap("btn_share_report_text")
        assertEquals("text/plain", sharedType())

        tap("btn_share_progress")
        tap("btn_share_report_image")
        var type: String? = null
        rule.waitUntil(10_000) { sharedType()?.also { type = it } != null }
        assertEquals("image/png", type)
    }

    @Test
    fun thumbnailOpensTheLargeFigure() {
        tap("btn_start_workout_treino-a-peito-triceps")
        tap("thumb_ex-supino-reto")
        rule.onNodeWithTag("figure_ex-supino-reto").assertIsDisplayed()
        rule.onNodeWithText("Imagem ilustrativa").assertIsDisplayed()
        tap("btn_close_figure")
        rule.onAllNodesWithTag("figure_ex-supino-reto").assertCountEquals(0)
    }

    @Test
    fun workoutViewShowsThePlanAndHasNoEditableField() {
        tap("btn_view_workout_treino-a-peito-triceps")
        rule.onNodeWithText("1. Supino Reto com Barra").assertIsDisplayed()
        rule.onNodeWithText("50 kg").assertIsDisplayed()
        rule.onNodeWithText("90s").assertIsDisplayed()
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        rule.onAllNodes(isToggleable()).assertCountEquals(0)

        rule.onNodeWithTag("workout_view_list").performScrollToNode(hasText("6. Tríceps Corda no Pulley"))
        rule.onNodeWithText("6. Tríceps Corda no Pulley").assertIsDisplayed()

        tap("btn_close_workout_view")
        rule.onNodeWithTag("fab_add_workout").assertIsDisplayed()
    }

    @Test
    fun runsAWorkoutAndSeesTheProgress() {
        val start = "btn_start_workout_treino-a-peito-triceps"
        val lastSet = viewModel.repository.workouts.value.first().exercicios.first().series - 1
        fun finish() {
            tap("btn_finish_active")
            tap("btn_confirm_finish")
            // O treino concluído aparece na hora, inteiro
            rule.onNodeWithTag("session_card_" + viewModel.repository.sessions.value.last().id).assertIsDisplayed()
        }
        tap(start)
        rule.onNodeWithTag("input_log_carga_0-0").assertTextEquals("50")
        finish()
        rule.onNodeWithText("8×50 kg, 8×50 kg, 8×50 kg, 8×50 kg").assertIsDisplayed()
        tap("btn_close_progress")

        tap(start)
        rule.onNodeWithTag("input_log_carga_0-$lastSet").performTextReplacement("55")
        rule.onNodeWithTag("input_log_reps_0-$lastSet").performTextReplacement("6")
        // Sair da tela não perde o que foi digitado
        tap("btn_leave_active")
        rule.onNodeWithText("Continuar").assertIsDisplayed()
        tap(start)
        rule.onNodeWithTag("input_log_carga_0-$lastSet").assertTextEquals("55")
        tap("btn_finish_active")
        rule.onNodeWithText("Supino Reto com Barra: 6 × 55 kg", substring = true).assertIsDisplayed()
        tap("btn_confirm_finish")
        tap("btn_close_progress")

        tap(start)
        rule.onNodeWithTag("input_log_carga_0-0").assertTextEquals("55")
        rule.onNodeWithTag("input_log_reps_0-0").assertTextEquals("6")
        tap("btn_discard_active")
        tap("btn_confirm_discard")

        tap("btn_open_progress")
        rule.onNodeWithText("8×50 kg, 8×50 kg, 8×50 kg, 6×55 kg").performClick()
        rule.onNodeWithTag("progress_value").assertTextEquals("55 kg")
        rule.onNodeWithTag("btn_delete_session_" + viewModel.repository.sessions.value.last().id).performScrollTo().performClick()
        tap("btn_confirm_delete_session")
        rule.onNodeWithTag("progress_value").assertTextEquals("50 kg")
        tap("btn_close_progress")
        rule.onNodeWithTag("fab_add_workout").assertIsDisplayed()
    }

    @Test
    fun createsAnExerciseAndUsesItInANewWorkout() {
        tap("tab_exercicios")
        tap("fab_add_exercise")
        tap("btn_save_exercise")
        rule.onNodeWithText("Digite um nome.").assertIsDisplayed()
        rule.onNodeWithTag("input_exercise_name").performTextInput("Afundo")
        tap("btn_save_exercise")
        rule.onNodeWithTag("fab_add_exercise").assertIsDisplayed()

        tap("tab_treinos")
        tap("fab_add_workout")
        tap("btn_save_workout")
        rule.onNodeWithText("Por favor, digite um nome para o treino.").assertIsDisplayed()
        rule.onNodeWithTag("input_workout_name").performTextInput("Treino C")
        tap("btn_open_exercise_picker")
        rule.onNodeWithTag("input_search_picker").performTextInput("afundo")
        rule.onNodeWithText("Afundo").performClick()
        tap("btn_confirm_exercise_picker")
        rule.onNodeWithTag("input_ref_carga_0").performScrollTo().performTextInput("12,5")
        rule.onNodeWithTag("input_ref_series_0").performTextReplacement("4")
        tap("btn_save_workout")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Treino C"))
        rule.onNodeWithText("Treino C").assertIsDisplayed()
        // O aviso de treino salvo cobre o botão do último cartão por alguns segundos
        rule.mainClock.advanceTimeBy(6_000)
        tap("btn_view_workout_" + viewModel.repository.workouts.value.first { it.nome == "Treino C" }.id)
        rule.onNodeWithText("1. Afundo").assertIsDisplayed()
        rule.onNodeWithText("4").assertIsDisplayed()
        rule.onNodeWithText("12,5 kg").assertIsDisplayed()
    }

    @Test
    fun replacesAnExerciseInUseBeforeDeletingIt() {
        tap("tab_exercicios")
        rule.onNodeWithTag("input_search_exercise").performTextInput("supino reto com barra")
        rule.onNodeWithContentDescription("Opções de Supino Reto com Barra").performClick()
        tap("btn_delete_exercise_ex-supino-reto")
        tap("btn_conflict_replace")
        rule.onNodeWithTag("input_search_picker").performTextInput("rosca")
        rule.onNodeWithText("Rosca Direta com Barra W").performClick()
        // Nomes diferentes: não junta os históricos sem a pessoa marcar
        rule.onNodeWithTag("check_same_movement").assertIsOff()
        tap("btn_confirm_replace")

        rule.onNodeWithTag("exercise_card_ex-supino-reto").assertDoesNotExist()
        tap("tab_treinos")
        // No lugar do supino no treino A, além da que o treino B já tinha
        rule.onAllNodesWithText("Rosca Direta com Barra W").assertCountEquals(2)
    }

    @Test
    fun opensQrCodeForADefaultWorkout() {
        rule.onNodeWithContentDescription("Opções de Treino A", substring = true).performClick()
        rule.onNodeWithTag("btn_share_workout_treino-a-peito-triceps").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("btn_open_qr_dialog").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("btn_open_qr_dialog").performScrollTo().performClick()
        rule.onNodeWithText("Fechar").assertIsDisplayed()
    }

    /** Texto entregue ao seletor de apps do Android. */
    private fun sharedText(): String {
        val chooser = shadowOf(rule.activity.application).nextStartedActivity
        return chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!.getStringExtra(Intent.EXTRA_TEXT)!!
    }

    @Test
    fun sendsTheWorkoutInTwoMessages() {
        rule.runOnUiThread {
            viewModel.prepareShareWorkout(viewModel.repository.workouts.value.first())
            viewModel.setTab(BottomTab.COMPARTILHAR)
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("btn_share_intent").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("btn_share_intent").performScrollTo().performClick()

        tap("btn_send_instructions")
        assertTrue(sharedText().contains("Treino A"))
        tap("btn_send_code")
        val code = sharedText()
        assertFalse(code.contains(Regex("\\s")))
        assertEquals("Treino A: Peito, Ombros e Tríceps", JsonSerialization.parseSharePackage(code).getOrThrow().treino.nome)
        rule.onNodeWithTag("btn_send_code").assertDoesNotExist()
    }

    @Test
    fun registersFiltersAndSharesVisits() {
        tap("tab_visitas")
        tap("fab_add_visit")
        rule.onNodeWithTag("input_visit_reference").performTextInput("João")
        rule.onNodeWithTag("input_visit_notes").performTextInput("Segredo")
        tap("btn_save_visit")
        rule.onNodeWithText("1 visita").assertIsDisplayed()

        rule.runOnUiThread { viewModel.repository.saveVisit(Visit(data = "2020-01-10", inicio = 600, fim = 660, referencia = "Maria")) }
        rule.onNodeWithText("2 visitas · 1h").assertIsDisplayed()
        rule.onNodeWithTag("input_filter_reference").performTextInput("joao")
        rule.onNodeWithText("1 visita").assertIsDisplayed()

        tap("btn_share_visits")
        tap("check_include_notes")
        tap("btn_confirm_share_visits")
        val text = sharedText()
        assertTrue(text.contains("João"))
        assertFalse(text.contains("Maria") || text.contains("Segredo"))
    }

    @Test
    fun choosesKnownReferencesWhenRegisteringAVisit() {
        rule.runOnUiThread {
            viewModel.repository.saveVisit(Visit(data = "2020-01-10", inicio = 600, referencia = "Maria, perna"))
            viewModel.setTab(BottomTab.VISITAS)
        }
        tap("fab_add_visit")
        rule.onNodeWithTag("reference_options").assertDoesNotExist()
        rule.onNodeWithTag("input_visit_reference").performTextInput("mar")
        rule.onNodeWithText("Maria").performClick()
        rule.onNodeWithText("perna").performClick()
        rule.onNodeWithTag("input_visit_reference").performTextInput("novo")
        tap("btn_save_visit")
        assertEquals("Maria, perna, novo", viewModel.repository.visits.value.first().referencia)
    }

    @Test
    fun switchesAMachineToUnitsDuringTheWorkout() {
        tap("btn_start_workout_treino-a-peito-triceps")
        tap("btn_unit_0")
        tap("unidade_0_unidades")
        rule.onNodeWithTag("unidade_0_estimativa").performTextInput("2")
        rule.onNodeWithText("50 un. ≈ 100 kg").assertIsDisplayed()
        tap("btn_add_set_0")
        rule.onNodeWithTag("input_log_carga_0-4").assertTextEquals("50")
        tap("btn_finish_active")
        tap("btn_confirm_finish")
        rule.onNodeWithText("(estimado)", substring = true).assertIsDisplayed()
        tap("btn_close_progress")
        rule.onNodeWithText("50 un.").assertIsDisplayed()
    }

    @Test
    fun studentSendsAWorkoutAndTheTrainerEvaluatesIt() {
        tap("btn_start_workout_treino-a-peito-triceps")
        rule.onNodeWithTag("input_log_carga_0-3").performTextReplacement("55")
        tap("btn_finish_active")
        tap("btn_confirm_finish")
        val session = viewModel.repository.sessions.value.single()
        tap("btn_send_session_${session.id}")
        val chooser = shadowOf(rule.activity.application).nextStartedActivity
        val message = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(message, "Supino Reto com Barra: 8×50 kg, 8×50 kg, 8×50 kg, 8×55 kg" in message)

        tap("btn_close_progress")
        receive(message)
        rule.onNodeWithText("8×50 kg, 8×50 kg, 8×50 kg, 8×55 kg").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("input_visit_reference").performTextInput("João")
        rule.onNodeWithTag("input_visit_notes").performTextInput("Boa evolução")
        tap("btn_save_visit")

        val visit = viewModel.repository.visits.value.single()
        assertEquals("João", visit.referencia)
        assertEquals(session, visit.treino)
        assertEquals(session.data, visit.data)

        // Importar de novo abre a avaliação salva em vez de duplicar
        rule.runOnUiThread { viewModel.analyzeImportPayload(message) }
        rule.onNodeWithText("Boa evolução").assertIsDisplayed()
        rule.onNodeWithTag("btn_send_evaluation").performScrollTo().performClick()
        assertEquals(visit, viewModel.repository.visits.value.single())
        val reply = sharedText()

        // A resposta volta para o treino do aluno, pelo mesmo lugar
        receive(reply)
        rule.onNodeWithTag("session_card_${session.id}").assertIsDisplayed()
        rule.onNodeWithText("Boa evolução").assertIsDisplayed()
    }

    private fun receive(text: String) {
        tap("tab_compartilhar")
        tap("subtab_import")
        rule.onNodeWithTag("input_import_code").performTextInput(text)
        rule.onNodeWithTag("btn_analyze_import").performScrollTo().performClick()
    }

    @Test
    fun correctsAFinishedWorkoutAndUndoesItsDeletion() {
        tap("btn_start_workout_treino-a-peito-triceps")
        rule.onNodeWithTag("active_workout_list").performScrollToNode(hasTestTag("input_active_note"))
        rule.onNodeWithTag("input_active_note").performTextInput("Dor no ombro")
        tap("btn_finish_active")
        tap("btn_confirm_finish")
        val repository = viewModel.repository
        val before = repository.sessions.value.single()
        val plan = repository.workouts.value
        rule.onNodeWithText("Dor no ombro").assertIsDisplayed()

        tap("btn_edit_session_${before.id}")
        rule.onNodeWithTag("input_log_carga_0-0").performTextReplacement("42,5")
        tap("btn_skip_1")
        tap("btn_save_session_edit")
        val after = repository.sessions.value.single()
        assertEquals(before.id, after.id)
        assertEquals(42.5, after.exercicios[0].series[0].carga!!, 0.0)
        assertEquals(before.exercicios[0].series.drop(1), after.exercicios[0].series.drop(1))
        assertEquals(before.exercicios.size - 1, after.exercicios.size)
        assertEquals("Dor no ombro", after.observacao)
        assertEquals(plan, repository.workouts.value)

        // O aviso da correção ainda está no rodapé
        rule.mainClock.advanceTimeBy(6_000)
        tap("btn_delete_history_${before.id}")
        tap("btn_confirm_delete_session")
        assertTrue(repository.sessions.value.isEmpty())
        rule.onNodeWithText("Desfazer").performClick()
        rule.waitForIdle()
        assertEquals(after, repository.sessions.value.single())
    }

    @Test
    fun undoesTheDeletionOfAWorkoutInTheSamePlace() {
        val before = viewModel.repository.workouts.value
        rule.runOnUiThread { viewModel.initiateDeleteWorkout(before.first()) }
        tap("btn_confirm_delete_workout")
        assertEquals(before.drop(1), viewModel.repository.workouts.value)
        rule.onNodeWithText("Desfazer").performClick()
        rule.waitForIdle()
        assertEquals(before, viewModel.repository.workouts.value)
    }

    @Test
    fun dragsAndCombinesExercisesInTheEditor() {
        val workout = viewModel.repository.workouts.value.first()
        fun order() = viewModel.editorWorkoutRefs.value.map { it.exercicioId }
        val ids = workout.exercicios.map { it.exercicioId }
        rule.runOnUiThread { viewModel.openEditWorkout(workout) }
        rule.waitForIdle()
        val height = rule.onNodeWithTag("workout_ref_0").fetchSemanticsNode().size.height.toFloat()
        rule.onNodeWithTag("drag_ref_0").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, height / 16)); advanceEventTime(16) }
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf(ids[1], ids[0]) + ids.drop(2), order())
        // O que foi digitado acompanha o exercício
        rule.onNodeWithTag("input_ref_carga_0").assertTextEquals("20")

        // Segurar perto da borda rola a lista até o fim
        rule.mainClock.autoAdvance = false
        val root = rule.onNodeWithTag("workout_editor_list").fetchSemanticsNode().boundsInRoot
        rule.onNodeWithTag("drag_ref_0").performTouchInput {
            down(center)
            repeat(30) { moveBy(Offset(0f, root.height / 30)); advanceEventTime(16) }
        }
        rule.mainClock.advanceTimeBy(4_000)
        rule.onNodeWithTag("workout_editor_list").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(listOf(ids[0]) + ids.drop(2) + ids[1], order())

        rule.onNodeWithTag("workout_editor_list").performScrollToNode(hasTestTag("btn_combo_0"))
        tap("btn_combo_0")
        tap("btn_save_workout")
        val saved = viewModel.repository.workouts.value.first().exercicios
        assertEquals(saved[0].combo, saved[1].combo)
        assertTrue(saved[0].combo != null && saved[2].combo == null)
        rule.onNodeWithText("Bi-set").assertIsDisplayed()
    }

    @Test
    fun cardioExercisesAskForMinutesAndDistance() {
        val treadmill = viewModel.repository.exercises.value.first { it.nome == "Caminhada na Esteira" }
        rule.runOnUiThread {
            viewModel.openCreateWorkout()
            viewModel.updateEditorName("Cardio")
            viewModel.setWorkoutExercises(setOf(treadmill.id))
        }
        rule.onNodeWithText("Minutos").assertIsDisplayed()
        rule.onNodeWithTag("input_ref_reps_0").assertTextEquals("20")
        rule.onNodeWithTag("input_ref_carga_0").performTextInput("2,5")
        tap("btn_save_workout")
        val saved = viewModel.repository.workouts.value.last()
        assertEquals(2.5, saved.exercicios.single().carga!!, 0.0)
        assertTrue(saved.exercicios.single().unidade.cardio)
    }

    @Test
    fun registersBodyMeasuresAndShowsTheCalendar() {
        tap("btn_open_progress")
        tap("tab_progress_corpo")
        tap("btn_add_body")
        rule.onNodeWithTag("btn_save_body").assertIsNotEnabled()
        rule.onNodeWithTag("input_body_peso").performTextInput("80,5")
        tap("btn_save_body")
        rule.onNodeWithTag("progress_value").assertTextEquals("80,5 kg")
        val record = viewModel.repository.bodyRecords.value.single()
        tap("btn_delete_body_${record.id}")
        rule.onNodeWithText("Desfazer").performClick()
        rule.waitForIdle()
        assertEquals(record, viewModel.repository.bodyRecords.value.single())
        tap("btn_close_progress")

        tap("btn_start_workout_treino-a-peito-triceps")
        tap("btn_finish_active")
        tap("btn_confirm_finish")
        val session = viewModel.repository.sessions.value.single()
        tap("tab_progress_calendario")
        rule.onNodeWithText("1 dia treinado").assertIsDisplayed()
        rule.onNodeWithTag("session_card_${session.id}").assertDoesNotExist()
        tap("day_${session.data}")
        rule.onNodeWithTag("progress_list").performScrollToNode(hasTestTag("session_card_${session.id}"))
        rule.onNodeWithTag("session_card_${session.id}").assertIsDisplayed()
    }

    @Test
    fun remindsOfTheBackupAndCanPostpone() {
        rule.onNodeWithTag("backup_reminder").assertDoesNotExist()
        rule.runOnUiThread { repeat(3) { viewModel.repository.saveVisit(Visit("v$it", todayIso(), 600 + it)) } }
        rule.onNodeWithTag("backup_reminder").assertIsDisplayed()
        tap("btn_backup_later")
        rule.onNodeWithTag("backup_reminder").assertDoesNotExist()
    }

    @Test
    fun linkFromTheCameraOpensTheReceivedWorkout() {
        val repository = viewModel.repository
        val code = JsonSerialization.sharePackageToBase64(repository.createSharePackage("treino-a-peito-triceps")!!)
        val before = repository.workouts.value.size
        rule.runOnUiThread {
            viewModel.openProgress()
            val link = Intent(Intent.ACTION_VIEW, Uri.parse(QrCodeHelper.linkFor(code)))
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(rule.activity, link)
        }
        tap("btn_confirm_import_workout")
        assertEquals(before + 1, repository.workouts.value.size)
    }

    @Test
    fun replacesAnExerciseFromTheWorkoutMenu() {
        rule.onNodeWithContentDescription("Opções de Treino A", substring = true).performClick()
        tap("btn_replace_in_treino-a-peito-triceps")
        tap("choose_replace_ex-crucifixo-cabo")
        rule.onNodeWithTag("input_search_picker").performTextInput("crucifixo reto na maquina")
        tap("replacement_lib-crucifixo-reto-na-maquina")
        tap("check_same_movement")
        tap("btn_confirm_replace")
        val ref = viewModel.repository.workouts.value.first().exercicios[2]
        assertEquals("lib-crucifixo-reto-na-maquina", ref.exercicioId)
        assertEquals(15.0, ref.carga!!, 0.0)
        // O da biblioteca continua disponível
        assertTrue(viewModel.repository.exercises.value.any { it.id == "ex-crucifixo-cabo" })
    }

    @Test
    fun askingToRestoreDefaultsNeedsConfirmation() {
        tap("btn_top_settings")
        rule.onNodeWithTag("btn_reset_defaults").performScrollTo().performClick()
        rule.onNodeWithText("Restaurar o padrão?").assertIsDisplayed()
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithText("Aparência").assertIsDisplayed()
    }

    @Test
    fun createsAMissingExerciseWhileChoosingForTheWorkout() {
        val workout = viewModel.repository.workouts.value.first()
        rule.runOnUiThread { viewModel.openEditWorkout(workout) }
        tap("btn_open_exercise_picker")
        // Marca um da biblioteca antes: a marcação não pode se perder
        val other = viewModel.repository.exercises.value.first { it.nome == "Caminhada na Esteira" }
        rule.onNodeWithTag("input_search_picker").performTextInput("caminhada na esteira")
        tap("pick_${other.id}")
        rule.onNodeWithTag("input_search_picker").performTextReplacement("supino torto")
        rule.onNodeWithText("Nenhum exercício encontrado.").assertIsDisplayed()

        // Desistir volta para a mesma busca
        rule.onNodeWithText("Criar \"Supino torto\"").performClick()
        tap("btn_cancel_exercise")
        rule.onNodeWithTag("input_search_picker").assertTextEquals("supino torto")

        tap("btn_create_in_picker")
        rule.onNodeWithTag("input_exercise_name").assertTextContains("Supino torto")
        tap("btn_save_exercise")
        val created = viewModel.repository.exercises.value.last()
        assertEquals("Supino torto", created.nome)
        rule.onNodeWithTag("pick_${created.id}").assertIsDisplayed().assertIsOn()
        tap("btn_confirm_exercise_picker")
        tap("btn_save_workout")
        assertEquals(
            workout.exercicios.map { it.exercicioId } + other.id + created.id,
            viewModel.repository.workouts.value.first().exercicios.map { it.exercicioId }
        )
    }
}
