package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import com.example.ui.FitTreinoViewModel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
        rule.runOnUiThread { viewModel.repository.resetToDefaults() }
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
        tap("btn_view_workout_" + viewModel.repository.workouts.value.first { it.nome == "Treino C" }.id)
        rule.onNodeWithText("1. Afundo").assertIsDisplayed()
        rule.onNodeWithText("4").assertIsDisplayed()
        rule.onNodeWithText("12,5 kg").assertIsDisplayed()
    }

    @Test
    fun replacesAnExerciseInUseBeforeDeletingIt() {
        tap("tab_exercicios")
        rule.onNodeWithContentDescription("Opções de Supino Reto com Barra").performClick()
        tap("btn_delete_exercise_ex-supino-reto")
        tap("btn_conflict_replace")
        rule.onNodeWithTag("input_search_picker").performTextInput("rosca")
        rule.onNodeWithText("Rosca Direta com Barra W").performClick()

        rule.onNodeWithTag("exercise_card_ex-supino-reto").assertDoesNotExist()
        tap("tab_treinos")
        rule.onNodeWithText("Rosca Direta com Barra W").assertIsDisplayed()
    }

    @Test
    fun opensQrCodeForADefaultWorkout() {
        rule.onNodeWithContentDescription("Opções de Treino A", substring = true).performClick()
        rule.onNodeWithTag("btn_share_workout_treino-a-peito-triceps").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("btn_open_qr_dialog").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("btn_open_qr_dialog").performScrollTo().performClick()
        rule.onNodeWithText("Fechar").assertIsDisplayed()
    }

    @Test
    fun askingToRestoreDefaultsNeedsConfirmation() {
        tap("btn_top_settings")
        rule.onNodeWithTag("btn_reset_defaults").performScrollTo().performClick()
        rule.onNodeWithText("Restaurar o padrão?").assertIsDisplayed()
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithText("Aparência").assertIsDisplayed()
    }
}
