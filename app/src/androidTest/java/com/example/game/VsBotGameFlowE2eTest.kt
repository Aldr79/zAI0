package com.example.game

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.ui.TicTacToeScreen
import com.example.game.ui.theme.TicTacToeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * E2E-поток `VS_BOT` через Compose UI (`docs/SPEC_bot_ai.md`).
 *
 * Ход бота отложен на `BOT_THINK_DELAY_MS` (600 мс) в реальном `Dispatchers.Main`,
 * поэтому тест ждёт условие (индикатор хода + число занятых клеток), а не фиксированную
 * паузу. Конкретная клетка бота не проверяется: сложность `MEDIUM` играет валидно,
 * но не детерминированно предсказуемо для UI-контракта.
 */
@RunWith(AndroidJUnit4::class)
class VsBotGameFlowE2eTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun launch() {
        val viewModel = TicTacToeViewModel(SavedStateHandle())
        composeTestRule.setContent {
            val state by viewModel.uiState.collectAsState()
            TicTacToeTheme {
                TicTacToeScreen(uiState = state, onIntent = viewModel::onIntent)
            }
        }
    }

    private fun click(tag: String) {
        composeTestRule.onNodeWithTag(tag).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun stateDescription(tag: String): String? =
        composeTestRule.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.StateDescription)

    private fun filledCells(): Int = (0..8).count { index ->
        runCatching { stateDescription("cell_$index") }.getOrNull()
            ?.startsWith("занято") == true
    }

    private fun firstFreeCell(): Int {
        val free = (0..8).firstOrNull { index ->
            runCatching { stateDescription("cell_$index") }.getOrNull() == "свободно"
        }
        return requireNotNull(free) { "на поле не осталось свободных клеток" }
    }

    /** Ждёт, пока ход вернётся человеку: индикатор нужного текста и ожидаемое число символов. */
    private fun waitForHumanTurn(expectedTurnText: String, expectedFilled: Int) {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            runCatching {
                composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals(expectedTurnText)
                filledCells() == expectedFilled
            }.isSuccess
        }
    }

    @Test
    fun vsBotModeRevealsDifficultyAndFirstMoverControls() {
        launch()

        composeTestRule.onNodeWithTag("difficulty_selector").assertDoesNotExist()
        click("mode_vs_bot")

        composeTestRule.onNodeWithTag("difficulty_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("first_move_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("human_symbol_label").assertTextEquals("Вы — X")
        composeTestRule.onNodeWithTag("difficulty_medium").assertIsSelected()

        click("difficulty_hard")
        composeTestRule.onNodeWithTag("difficulty_hard").assertIsSelected()
        composeTestRule.onNodeWithTag("difficulty_medium").assertIsNotSelected()

        click("first_bot")
        composeTestRule.onNodeWithTag("first_bot").assertIsSelected()
        composeTestRule.onNodeWithTag("first_human").assertIsNotSelected()
        composeTestRule.onNodeWithTag("human_symbol_label").assertTextEquals("Вы — O")

        click("mode_pvp")
        composeTestRule.onNodeWithTag("difficulty_selector").assertDoesNotExist()
        composeTestRule.onNodeWithTag("first_move_selector").assertDoesNotExist()
    }

    @Test
    fun vsBotHumanFirst_botMovesAndReturnsControl() {
        launch()
        click("mode_vs_bot")
        click("difficulty_easy")
        click("first_human")

        click("cell_4") // центр — свободен при любом выборе сложности
        waitForHumanTurn("Ход: X", expectedFilled = 2)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: X")
        assertEquals("после хода человека и ответа бота на поле два символа", 2, filledCells())

        // Управление действительно вернулось: следующий ход человека принимается.
        click("cell_${firstFreeCell()}")
        waitForHumanTurn("Ход: X", expectedFilled = 4)
        assertEquals(4, filledCells())
    }

    @Test
    fun vsBotBotFirst_botOpensThenHumanMoveIsAccepted() {
        launch()
        click("mode_vs_bot")

        click("first_bot")
        waitForHumanTurn("Ход: O", expectedFilled = 1)
        composeTestRule.onNodeWithTag("human_symbol_label").assertTextEquals("Вы — O")
        assertEquals("бот открыл раунд одним ходом", 1, filledCells())

        click("cell_${firstFreeCell()}")
        waitForHumanTurn("Ход: O", expectedFilled = 3)

        assertEquals("ход человека принят, бот ответил", 3, filledCells())
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: O")
        composeTestRule.onNodeWithTag("new_game_button").assertExists()
    }

    private companion object {
        const val WAIT_TIMEOUT_MS = 10_000L
    }
}
