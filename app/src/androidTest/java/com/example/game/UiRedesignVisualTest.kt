package com.example.game

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.ui.TicTacToeScreen
import com.example.game.ui.theme.TicTacToeTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Новый визуал `FEAT-04` (`docs/UI_UX_SPEC.md` §4.1, §5.1, §5.8): wordmark и подписи
 * групп появились только в редизайне, CTA вырос до 52 dp.
 *
 * Здесь намеренно нет ни одного жеста со скроллом и ни одной проверки press/ripple:
 * такие шаги зависят от размера экрана и анимаций, их место — ручной чек-лист
 * `docs/qa/PROTOCOL_ui_ux.md`. Всё остальное (клетки, чипы, счёт, линия победы)
 * уже покрыто `TicTacToeScreenTest`, `AccessibilityContractE2eTest` и e2e-потоками.
 */
@RunWith(AndroidJUnit4::class)
class UiRedesignVisualTest {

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

    @Test
    fun brandHeaderAndModeCaptionAreRendered() {
        launch()

        composeTestRule.onNodeWithText("Крестики-нолики").assertExists()
        composeTestRule.onNodeWithText("Режим").assertExists()
    }

    @Test
    fun newGameButtonIsVisibleAndMeetsTouchTarget() {
        launch()

        val node = composeTestRule.onNodeWithTag("new_game_button")
        node.assertIsDisplayed()

        val minPx = with(composeTestRule.density) { 48.dp.roundToPx() }
        val height = node.fetchSemanticsNode().size.height
        assertTrue(
            "CTA «Новая игра» должна быть не ниже 48 dp, фактическая высота $height px",
            height >= minPx
        )
    }
}
