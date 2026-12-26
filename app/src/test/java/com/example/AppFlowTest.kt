package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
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

    @Test
    fun runsAWorkoutFromStartToSummary() {
        tap("btn_execute_workout_treino-a-peito-triceps")
        rule.onNodeWithTag("input_reps_0-0").performTextInput("9")
        rule.onNodeWithTag("input_carga_0-0").performTextInput("52,5")
        rule.onNodeWithTag("set_check_0-0").assertIsOff().performClick()
        rule.onNodeWithTag("set_check_0-0").assertIsOn()
        rule.onNodeWithTag("rest_notice").assertIsDisplayed()
        rule.onNodeWithText("Ok").performClick()
        rule.onNodeWithTag("rest_notice").assertDoesNotExist()

        // Todos os exercícios estão na mesma lista
        val list = rule.onNodeWithTag("workout_exercise_list")
        list.performScrollToNode(hasText("Tríceps Corda no Pulley"))
        rule.onNodeWithText("Tríceps Corda no Pulley").assertIsDisplayed()

        // Finalizar antes da hora permite voltar sem perder o que foi digitado
        tap("btn_finish_workout")
        rule.onNodeWithText("1 de 19").assertIsDisplayed()
        rule.onNodeWithText("Continuar treinando").performClick()
        list.performScrollToIndex(0)
        rule.onNodeWithTag("input_reps_0-0").assertTextEquals("9")
        rule.onNodeWithTag("input_carga_0-0").assertTextEquals("52,5")

        tap("btn_finish_workout")
        tap("btn_close_finished_summary")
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
        tap("btn_save_workout")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Treino C"))
        rule.onNodeWithText("Treino C").assertIsDisplayed()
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
