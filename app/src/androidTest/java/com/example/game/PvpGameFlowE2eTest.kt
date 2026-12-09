package com.example.game

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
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
 * E2E-поток PvP через Compose UI (`docs/SPEC_core_gameplay.md`, `docs/ARCHITECTURE.md` §9).
 *
 * Тесты идут только через видимый интерфейс: клики по клеткам, индикатор хода,
 * счёт и «Новая игра». Никаких обращений к внутренностям ViewModel — проверяется
 * то, что видит игрок. Запуск: `connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class PvpGameFlowE2eTest {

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

    private fun clickCell(index: Int) {
        composeTestRule.onNodeWithTag("cell_$index").performClick()
        composeTestRule.waitForIdle()
    }

    private fun clickCells(vararg indices: Int) = indices.forEach { clickCell(it) }

    private fun newGame() {
        composeTestRule.onNodeWithTag("new_game_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun filledCells(): Int = (0..8).count { index ->
        composeTestRule.onAllNodesWithContentDescription("Клетка ${index + 1}, X")
            .fetchSemanticsNodes().isNotEmpty() ||
            composeTestRule.onAllNodesWithContentDescription("Клетка ${index + 1}, O")
                .fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun xWinsHorizontally_showsWinTurnAndScore() {
        launch()

        clickCells(0, 3, 1, 4, 2)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил X!")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 0")
        composeTestRule.onNodeWithTag("score_draws").assertTextEquals("Ничьи: 0")
        composeTestRule.onNodeWithContentDescription("Клетка 1, X").assertIsDisplayed()
    }

    @Test
    fun oWinsHorizontally_showsWinAndScoreForO() {
        launch()

        // X: 1-я, 3-я и 9-я клетки; O забирает среднюю горизонталь 4-5-6.
        clickCells(0, 3, 1, 4, 8, 5)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил O!")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 1")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 0")
    }

    @Test
    fun fullBoardWithoutLine_showsDraw() {
        launch()

        clickCells(0, 1, 2, 3, 5, 4, 6, 8, 7)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ничья!")
        composeTestRule.onNodeWithTag("score_draws").assertTextEquals("Ничьи: 1")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 0")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 0")
        assertEquals("все девять клеток заняты", 9, filledCells())
    }

    @Test
    fun occupiedCellClick_isIgnoredByUi() {
        launch()
        clickCell(0)

        clickCell(0)

        composeTestRule.onNodeWithContentDescription("Клетка 1, X").assertIsDisplayed()
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: O")
        assertEquals("после повторного клика на поле остался один символ", 1, filledCells())
    }

    @Test
    fun clicksAfterFinal_changeNothing() {
        launch()
        clickCells(0, 3, 1, 4, 2)

        clickCell(5)
        clickCell(0)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил X!")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithContentDescription("Клетка 6, пусто").assertIsDisplayed()
        assertEquals("после финала новых символов не появилось", 5, filledCells())
    }

    @Test
    fun newGameAfterWin_clearsBoardAndKeepsScore() {
        launch()
        clickCells(0, 3, 1, 4, 2)

        newGame()

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: X")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 0")
        assertEquals("поле очищено", 0, filledCells())
        for (index in 0..8) {
            composeTestRule.onNodeWithContentDescription("Клетка ${index + 1}, пусто")
                .assertExists()
        }
    }

    @Test
    fun scoreAccumulatesAcrossRounds() {
        launch()
        clickCells(0, 3, 1, 4, 2) // X
        newGame()
        clickCells(0, 3, 1, 4, 8, 5) // O

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил O!")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 1")
    }
}
