package com.example.game

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.ui.TicTacToeScreen
import androidx.lifecycle.SavedStateHandle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicTacToeScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun ticTacToeScreen_displaysInitialState() {
        val viewModel = TicTacToeViewModel(savedStateHandle = SavedStateHandle())
        composeTestRule.setContent {
            TicTacToeScreen(
                uiState = viewModel.uiState,
                onIntent = viewModel::onIntent
            )
        }
        composeTestRule.onNodeWithText("Ход: X").assertIsDisplayed()
        composeTestRule.onNodeWithText("X: 0").assertIsDisplayed()
        composeTestRule.onNodeWithText("O: 0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ничьи: 0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Новая игра").assertIsDisplayed()
    }
}
