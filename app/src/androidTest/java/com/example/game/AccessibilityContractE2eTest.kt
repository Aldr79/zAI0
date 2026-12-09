package com.example.game

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.ui.TicTacToeScreen
import com.example.game.ui.theme.TicTacToeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * a11y-инварианты этапа 3 (`docs/ARCHITECTURE.md` §9) через семантику Compose UI.
 *
 * Проверяются ровно те контракты, которые зафиксированы в документации: точные
 * `contentDescription`/`stateDescription`, `selected` линии победы, `liveRegion`
 * индикатора хода, теги и тексты счёта, цели ≥ 48 dp, поведение при `fontScale 2.0`
 * и в тёмной теме. Озвучка TalkBack на слух — ручной шаг протокола.
 */
@RunWith(AndroidJUnit4::class)
class AccessibilityContractE2eTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun launch(darkTheme: Boolean = false, fontScale: Float = 1f) {
        val viewModel = TicTacToeViewModel(SavedStateHandle())
        composeTestRule.setContent {
            val state by viewModel.uiState.collectAsState()
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale)
            ) {
                TicTacToeTheme(darkTheme = darkTheme) {
                    Box(modifier = Modifier) {
                        TicTacToeScreen(uiState = state, onIntent = viewModel::onIntent)
                    }
                }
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

    private fun nodeSizePx(tag: String) = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().size

    @Test
    fun cellsExposeExactContentDescriptionOnStart() {
        launch()

        for (index in 0..8) {
            composeTestRule.onNodeWithContentDescription("Клетка ${index + 1}, пусто")
                .assertExists()
            composeTestRule.onNodeWithTag("cell_$index").assertIsEnabled()
        }
    }

    @Test
    fun cellStateDescriptionReflectsOccupancy() {
        launch()

        assertEquals("свободно", stateDescription("cell_0"))
        click("cell_0")
        assertEquals("занято X", stateDescription("cell_0"))
        composeTestRule.onNodeWithContentDescription("Клетка 1, X").assertExists()

        click("cell_4")
        assertEquals("занято O", stateDescription("cell_4"))
        composeTestRule.onNodeWithContentDescription("Клетка 5, O").assertExists()
        assertEquals("свободно", stateDescription("cell_8"))
    }

    @Test
    fun winningLineCellsAreSelectedAndAnnounced() {
        launch()
        for (index in listOf(0, 3, 1, 4, 2)) {
            click("cell_$index")
        }

        for (index in listOf(0, 1, 2)) {
            composeTestRule.onNodeWithTag("cell_$index").assertIsSelected()
            assertEquals(
                "занято X, выигрышная клетка",
                stateDescription("cell_$index")
            )
        }
        for (index in listOf(3, 4, 5, 6, 7, 8)) {
            composeTestRule.onNodeWithTag("cell_$index").assertIsNotSelected()
            assertTrue(
                "клетка $index не должна быть помечена как выигрышная",
                stateDescription("cell_$index")?.endsWith("выигрышная клетка") != true
            )
        }
    }

    @Test
    fun cellsWithoutActionAreDisabledWithStateDescription() {
        launch()
        click("cell_0")
        // занятая клетка — не интерактивна
        composeTestRule.onNodeWithTag("cell_0").assertIsNotEnabled()
        // свободная клетка в идущем раунде — интерактивна
        composeTestRule.onNodeWithTag("cell_1").assertIsEnabled()

        click("cell_3")
        click("cell_1")
        click("cell_4")
        click("cell_2") // X победил
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Победил X!")

        for (index in 0..8) {
            composeTestRule.onNodeWithTag("cell_$index").assertIsNotEnabled()
        }
        assertEquals("свободно", stateDescription("cell_5"))
    }

    @Test
    fun turnIndicatorIsPoliteLiveRegion() {
        launch()

        val liveRegion = composeTestRule.onNodeWithTag("turn_indicator")
            .fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.LiveRegion)

        assertEquals(LiveRegionMode.Polite, liveRegion)
    }

    @Test
    fun scoreTextsAndReadingsAreExact() {
        launch()

        val expected = mapOf(
            "score_x" to ("X: 0" to "Побед X: 0"),
            "score_o" to ("O: 0" to "Побед O: 0"),
            "score_draws" to ("Ничьи: 0" to "Ничьих: 0")
        )
        for ((tag, pair) in expected) {
            val (text, description) = pair
            composeTestRule.onNodeWithTag(tag).assertTextEquals(text)
            assertEquals(
                "чтение элемента $tag",
                description,
                composeTestRule.onNodeWithTag(tag).fetchSemanticsNode()
                    .config.getOrNull(SemanticsProperties.ContentDescription)?.single()
            )
        }
    }

    @Test
    fun scoreRowSurvivesFontScale2() {
        launch(fontScale = 2f)

        val rootWidth = composeTestRule.onRoot().fetchSemanticsNode().size.width
        for ((tag, text) in listOf("score_x" to "X: 0", "score_o" to "O: 0", "score_draws" to "Ничьи: 0")) {
            val node = composeTestRule.onNodeWithTag(tag)
            node.assertTextEquals(text)
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "$tag не должен выходить за ширину экрана при fontScale 2.0: $bounds",
                bounds.left >= 0f && bounds.right <= rootWidth
            )
        }
        composeTestRule.onNodeWithTag("turn_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("new_game_button").assertExists()
    }

    @Test
    fun interactiveChipsAreAtLeast48DpTall() {
        launch()
        val minPx = with(composeTestRule.density) { 48.dp.roundToPx() }

        for (tag in listOf("mode_pvp", "mode_vs_bot")) {
            assertTrue(
                "цель $tag должна быть не ниже 48 dp",
                nodeSizePx(tag).height >= minPx
            )
        }

        click("mode_vs_bot")
        for (tag in listOf(
            "difficulty_easy", "difficulty_medium", "difficulty_hard",
            "first_human", "first_bot"
        )) {
            assertTrue(
                "цель $tag должна быть не ниже 48 dp",
                nodeSizePx(tag).height >= minPx
            )
        }
        // Клетки поля — треть ширины поля, на любом устройстве ≥ 48 dp.
        assertTrue("клетка поля должна быть не ниже 48 dp", nodeSizePx("cell_0").height >= minPx)
    }

    @Test
    fun darkThemeKeepsContentReadable() {
        launch(darkTheme = true)

        composeTestRule.onNodeWithTag("tictactoe_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("board").assertIsDisplayed()
        composeTestRule.onNodeWithTag("turn_indicator").assertTextEquals("Ход: X")
        composeTestRule.onNodeWithTag("score_x").assertTextEquals("X: 0")
        composeTestRule.onNodeWithTag("new_game_button").assertExists()
        for (index in 0..8) {
            composeTestRule.onNodeWithContentDescription("Клетка ${index + 1}, пусто")
                .assertExists()
        }
    }
}
