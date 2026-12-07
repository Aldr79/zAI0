package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.game.domain.BotDifficulty
import com.example.game.domain.BotEngine
import com.example.game.domain.Cell
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.GameState
import com.example.game.domain.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * QA, круг 1 FEAT-02: независимая проверка гонок, отмены протухшего хода
 * и детерминизма после process death. Дополняет набор разработчика.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BotViewModelQaRaceTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        TicTacToeViewModel(handle, dispatcher)

    private fun TicTacToeViewModel.click(index: Int) =
        onIntent(TicTacToeIntent.CellClicked(index))

    /** Снимок ровно того, что переживёт process death. */
    private fun snapshot(handle: SavedStateHandle): SavedStateHandle {
        val map = mutableMapOf<String, Any>()
        handle.keys().forEach { key ->
            val value = handle.get<Any?>(key)
            if (value != null) map[key] = value
        }
        return SavedStateHandle(map)
    }

    // --- AC-B17 / AC-B18 / EB-06: process death в момент хода бота ----------

    @Test
    fun `bot move after process death equals the uninterrupted continuation`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 999L))
            val original = viewModel(handle)
            original.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
            original.click(0) // X человека, теперь думает бот
            assertTrue(original.uiState.value.isBotThinking)

            // Процесс умирает именно в этот момент: состояние уже в handle,
            // isBotThinking не сохраняется.
            val restoredHandle = snapshot(handle)
            advanceUntilIdle()
            val expected = original.uiState.value
            assertEquals(2, expected.moveCount)
            assertFalse(expected.isBotThinking)

            val restored = viewModel(restoredHandle)
            assertTrue(restored.uiState.value.isBotThinking, "бот должен перепланировать ход")
            assertEquals(1, restored.uiState.value.moveCount)

            advanceUntilIdle()

            assertEquals(expected.board, restored.uiState.value.board)
            assertEquals(2, restored.uiState.value.moveCount)
            assertEquals(expected.score, restored.uiState.value.score)
            assertEquals(Player.X, restored.uiState.value.currentPlayer)
            assertFalse(restored.uiState.value.isBotThinking)
        }

    @Test
    fun `restored bot-first game plays exactly one first move, no duplicate`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 4242L))
            val vm = viewModel(handle)
            vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
            vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
            assertTrue(vm.uiState.value.isBotThinking)

            val restoredHandle = snapshot(handle)
            val restored = viewModel(restoredHandle)
            assertTrue(restored.uiState.value.isBotThinking)

            advanceUntilIdle()

            assertEquals(1, restored.uiState.value.moveCount)
            assertEquals(1, restored.uiState.value.board.count { it != Cell.EMPTY })
            assertEquals(Cell.X, restored.uiState.value.board.single { it != Cell.EMPTY })
        }

    @Test
    fun `same seed and move count give the same MEDIUM move after restoration`() =
        runTest(dispatcher) {
            fun play(handle: SavedStateHandle): List<Cell> {
                val vm = viewModel(handle)
                vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
                vm.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.MEDIUM))
                vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
                advanceUntilIdle()
                // Человек играет O в наивную клетку, пока раунд не кончится.
                var guard = 0
                while (vm.uiState.value.status == com.example.game.domain.RoundStatus.IN_PROGRESS &&
                    guard++ < 10
                ) {
                    val cell = vm.uiState.value.board.indexOfFirst { it == Cell.EMPTY }
                    if (cell < 0) break
                    vm.click(cell)
                    advanceUntilIdle()
                }
                return vm.uiState.value.board
            }

            val first = play(SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 2024L)))
            val second = play(SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 2024L)))

            assertEquals(first, second)
        }

    // --- AC-B15 / EB-02: «Новая игра» во время раздумий ---------------------

    @Test
    fun `new game during a human-first thinking window leaves no stale move`() =
        runTest(dispatcher) {
            val vm = viewModel(SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 11L)))
            vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
            vm.click(0)
            assertTrue(vm.uiState.value.isBotThinking)

            vm.onIntent(TicTacToeIntent.NewGameClicked)

            // Новый раунд начинается с человека: бот не должен ходить вообще.
            assertFalse(vm.uiState.value.isBotThinking)
            assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })

            advanceUntilIdle()

            assertEquals(0, vm.uiState.value.moveCount)
            assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY }, "протухший ход бота применился")
        }

    // --- AC-B19 / EB-03: смена сложности во время раздумий ------------------

    @Test
    fun `difficulty switch during thinking plays exactly one move of the new level`() =
        runTest(dispatcher) {
            val vm = viewModel(SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 55L)))
            vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
            vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
            assertTrue(vm.uiState.value.isBotThinking)

            vm.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.HARD))

            advanceUntilIdle()

            val expected = BotEngine.chooseMove(GameState(), BotDifficulty.HARD, Random(0))
            assertEquals(1, vm.uiState.value.moveCount)
            assertEquals(Cell.X, vm.uiState.value.board[expected!!])
            assertEquals(1, vm.uiState.value.board.count { it != Cell.EMPTY })
            assertEquals(BotDifficulty.HARD, vm.uiState.value.config.difficulty)
            assertFalse(vm.uiState.value.isBotThinking)
        }

    // --- AC-B03 / EB-04: смена режима во время раздумий ---------------------

    @Test
    fun `mode switch to PVP during thinking cancels the pending bot move`() =
        runTest(dispatcher) {
            val vm = viewModel(SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 7L)))
            vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
            vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
            assertTrue(vm.uiState.value.isBotThinking)

            vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.PVP))

            assertEquals(GameMode.PVP, vm.uiState.value.config.mode)
            assertFalse(vm.uiState.value.isBotThinking)
            assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })

            advanceUntilIdle()

            assertEquals(0, vm.uiState.value.moveCount, "бот сделал ход в PvP")
            assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })

            // И PvP после этого полностью живой.
            vm.click(4)
            assertEquals(Cell.X, vm.uiState.value.board[4])
        }

    // --- AC-B25: бот не ходит в PvP ----------------------------------------

    @Test
    fun `PVP with a completed round stays still while time passes`() = runTest(dispatcher) {
        val vm = viewModel()
        listOf(0, 3, 1, 4, 2).forEach { vm.click(it) }
        val finished = vm.uiState.value
        advanceUntilIdle()
        assertEquals(finished, vm.uiState.value)
        assertFalse(vm.uiState.value.isBotThinking)
    }
}
