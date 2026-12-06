package com.example.game

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.ui.TicTacToeScreen
import com.example.game.ui.theme.TicTacToeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * QA Compose UI-набор для FEAT-01 (`docs/SPEC_core_gameplay.md`, §4 и §7).
 * Экран получает `TicTacToeUiState` + обработчик интентов, поэтому тесты
 * работают как на реальной ViewModel, так и без Android-эмулятора в CI
 * (запуск — `connectedDebugAndroidTest` на устройстве/эмуляторе).
 */
@RunWith(AndroidJUnit4::class)
class TicTacToeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun launch(handle: SavedStateHandle = SavedStateHandle()): TicTacToeViewModel {
        val viewModel = TicTacToeViewModel(handle)
        composeTestRule.setContent {
            val state by viewModel.uiState.collectAsState()
            TicTacToeTheme {
                TicTacToeScreen(uiState = state, onIntent = viewModel::onIntent)
            }
        }
        return viewModel
    }

    private fun clickCell(index: Int) {
        composeTestRule.onNodeWithTag("cell_$index").performClick()
        composeTestRule.waitForIdle()
    }

    private fun clickCells(vararg indices: Int) = indices.forEach { clickCell(it) }

    // --- AC-01: стартовый экран ------------------------------------------

    @Test
    fun ac01_initialScreen_showsEmptyBoardTurnAndZeroScore() {
        launch()

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: X")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 0")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 0")
        composeTestRule.onNodeWithTag("score_draws").assertTextEquals("Ничьи: 0")
        composeTestRule.onNodeWithTag("new_game_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Новая игра").assertIsDisplayed()

        for (index in 0..8) {
            composeTestRule.onNodeWithContentDescription("Клетка ${index + 1}, пусто").assertExists()
        }
    }

    // --- AC-19: контракт testTag -----------------------------------------

    @Test
    fun ac19_allRequiredTestTagsArePresent() {
        launch()

        composeTestRule.onNodeWithTag("tictactoe_screen").assertExists()
        composeTestRule.onNodeWithTag("board").assertExists()
        for (index in 0..8) {
            composeTestRule.onNodeWithTag("cell_$index").assertExists()
        }
        composeTestRule.onNodeWithTag("turn_indicator").assertExists()
        composeTestRule.onNodeWithTag("score_x").assertExists()
        composeTestRule.onNodeWithTag("score_o").assertExists()
        composeTestRule.onNodeWithTag("score_draws").assertExists()
        composeTestRule.onNodeWithTag("new_game_button").assertExists()
    }

    // --- AC-02 / AC-03: ходы и смена индикатора --------------------------

    @Test
    fun ac02_clickCell0_placesXAndSwitchesTurnToO() {
        launch()

        clickCell(0)

        composeTestRule.onNodeWithContentDescription("Клетка 1, X").assertExists()
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: O")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 0")
    }

    // --- AC-04: занятая клетка -------------------------------------------

    @Test
    fun ac04_clickOnOccupiedCell_keepsStateAndTurn() {
        launch()
        clickCell(0)

        clickCell(0)

        composeTestRule.onNodeWithContentDescription("Клетка 1, X").assertExists()
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: O")
    }

    // --- AC-07: победа X по горизонтали ----------------------------------

    @Test
    fun ac07_horizontalWinForX_showsWinStatusLineAndScore() {
        launch()

        clickCells(0, 3, 1, 4, 2)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил X!")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithTag("score_o").assertTextEquals("O: 0")
    }

    // --- AC-06: после финала поле заблокировано --------------------------

    @Test
    fun ac06_clicksAfterWin_changeNothing() {
        launch()
        clickCells(0, 3, 1, 4, 2)
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил X!")

        clickCell(5)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил X!")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithContentDescription("Клетка 6, пусто").assertExists()
    }

    // --- AC-11: ничья ----------------------------------------------------

    @Test
    fun ac11_fullBoardWithoutLine_showsDraw() {
        launch()

        clickCells(0, 1, 2, 3, 5, 4, 6, 8, 7)

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ничья!")
        composeTestRule.onNodeWithTag("score_draws").assertTextEquals("Ничьи: 1")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 0")
    }

    // --- AC-15: «Новая игра» сохраняет счёт ------------------------------

    @Test
    fun ac15_newGameAfterWin_clearsBoardAndKeepsScore() {
        launch()
        clickCells(0, 3, 1, 4, 2)

        composeTestRule.onNodeWithTag("new_game_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: X")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 1")
        composeTestRule.onNodeWithContentDescription("Клетка 1, пусто").assertExists()
    }
}
