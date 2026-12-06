package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.game.domain.BotDifficulty
import com.example.game.domain.Cell
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.GameEngine
import com.example.game.domain.GameState
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus
import com.example.game.domain.Score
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

/**
 * Developer-набор FEAT-02 для [TicTacToeViewModel]: режимы, ход бота,
 * гонки с «Новой игрой», детерминизм сида и регрессия PvP.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TicTacToeBotViewModelTest {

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

    // --- AC-B01 / AC-B24 / AC-B25: PvP по умолчанию ------------------------

    @Test
    fun `PVP is the default mode and the bot never moves`() = runTest(dispatcher) {
        val vm = viewModel()

        assertEquals(GameMode.PVP, vm.uiState.value.config.mode)
        assertEquals(null, vm.uiState.value.humanSymbol)

        vm.click(0)
        advanceUntilIdle()

        assertEquals(Cell.X, vm.uiState.value.board[0])
        assertEquals(1, vm.uiState.value.moveCount)
        assertFalse(vm.uiState.value.isBotThinking)
        assertEquals("Ход: O", vm.uiState.value.turnText)
    }

    @Test
    fun `PVP wins still update the score exactly as in FEAT-01`() = runTest(dispatcher) {
        val vm = viewModel()
        listOf(0, 3, 1, 4, 2).forEach { vm.click(it) }

        assertEquals(RoundStatus.X_WON, vm.uiState.value.status)
        assertEquals(Score(xWins = 1), vm.uiState.value.score)
        assertEquals(listOf(0, 1, 2), vm.uiState.value.winningLine)
    }

    // --- AC-B02 / AC-B03: переключение режима ------------------------------

    @Test
    fun `switching to VS_BOT resets board and score and exposes selectors`() = runTest(dispatcher) {
        val vm = viewModel()
        listOf(0, 3, 1, 4, 2).forEach { vm.click(it) } // X победил
        assertEquals(1, vm.uiState.value.score.xWins)

        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))

        assertEquals(GameMode.VS_BOT, vm.uiState.value.config.mode)
        assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })
        assertEquals(Score(), vm.uiState.value.score)
        assertEquals(Player.X, vm.uiState.value.humanSymbol)
        assertEquals(Player.O, vm.uiState.value.botSymbol)
        assertEquals("Вы — X", vm.uiState.value.humanSymbolLabel)
    }

    @Test
    fun `switching back to PVP resets the match and stops the bot`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.moveCount > 0)

        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.PVP))
        advanceUntilIdle()

        assertEquals(GameMode.PVP, vm.uiState.value.config.mode)
        assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })
        assertEquals(null, vm.uiState.value.humanSymbol)
        assertEquals(0, vm.uiState.value.moveCount)
    }

    // --- AC-B04: человек первый -------------------------------------------

    @Test
    fun `human first move is followed by exactly one bot move`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.HARD))

        vm.click(0)
        assertTrue(vm.uiState.value.isBotThinking)
        assertEquals("Бот думает…", vm.uiState.value.turnText)
        assertEquals(1, vm.uiState.value.moveCount)

        advanceUntilIdle()

        assertFalse(vm.uiState.value.isBotThinking)
        assertEquals(2, vm.uiState.value.moveCount)
        assertEquals(Cell.X, vm.uiState.value.board[0])
        assertEquals(Player.X, vm.uiState.value.currentPlayer)
        assertEquals("Ход: X", vm.uiState.value.turnText)
    }

    // --- AC-B05: бот первый ------------------------------------------------

    @Test
    fun `bot moves first when selected and human plays O`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))

        assertEquals(Player.O, vm.uiState.value.humanSymbol)
        assertEquals("Вы — O", vm.uiState.value.humanSymbolLabel)
        assertTrue(vm.uiState.value.isBotThinking)

        advanceUntilIdle()

        assertFalse(vm.uiState.value.isBotThinking)
        assertEquals(1, vm.uiState.value.moveCount)
        assertEquals(Cell.X, vm.uiState.value.board.single { it != Cell.EMPTY })
        assertEquals(Player.O, vm.uiState.value.currentPlayer)
        assertEquals("Ход: O", vm.uiState.value.turnText)
    }

    // --- AC-B06 / EB-01: клик во время раздумий ----------------------------

    @Test
    fun `human click while the bot is thinking is ignored`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
        val before = vm.uiState.value

        vm.click(4)

        assertEquals(before, vm.uiState.value)

        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.moveCount)
    }

    // --- AC-B15 / EB-02: новая игра во время раздумий ----------------------

    @Test
    fun `new game during thinking does not produce a stale extra move`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
        assertTrue(vm.uiState.value.isBotThinking)

        vm.onIntent(TicTacToeIntent.NewGameClicked)
        assertTrue(vm.uiState.value.isBotThinking) // раунд снова начинается с бота

        advanceUntilIdle()

        // Ровно один ход нового раунда, а не два (старый отменён токеном).
        assertEquals(1, vm.uiState.value.moveCount)
    }

    // --- AC-B16: новая игра при боте-первом --------------------------------

    @Test
    fun `new game after a finished round schedules the bot again`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
        advanceUntilIdle()
        vm.click(vm.uiState.value.board.indexOfFirst { it == Cell.EMPTY }) // ход человека
        advanceUntilIdle()

        // Доходим до конца раунда: играем до финала.
        var guard = 0
        while (vm.uiState.value.status == RoundStatus.IN_PROGRESS && guard++ < 12) {
            val humanCell = vm.uiState.value.board.indexOfFirst { it == Cell.EMPTY }
            if (humanCell < 0) break
            vm.click(humanCell)
            advanceUntilIdle()
        }

        vm.onIntent(TicTacToeIntent.NewGameClicked)
        assertEquals(0, vm.uiState.value.moveCount)
        assertTrue(vm.uiState.value.isBotThinking)

        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.moveCount)
    }

    // --- AC-B19 / AC-B20: смена сложности и первого хода -------------------

    @Test
    fun `changing difficulty starts a new round but keeps the score`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.click(0)
        advanceUntilIdle()
        vm.click(3)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.board.any { it != Cell.EMPTY })
        val scoreBefore = vm.uiState.value.score

        vm.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.HARD))

        assertEquals(BotDifficulty.HARD, vm.uiState.value.config.difficulty)
        assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })
        assertEquals(scoreBefore, vm.uiState.value.score)
    }

    @Test
    fun `changing first mover switches human to O and starts a new round`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.click(0)
        advanceUntilIdle()

        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))

        assertEquals(FirstMover.BOT, vm.uiState.value.config.firstMover)
        assertEquals(Player.O, vm.uiState.value.humanSymbol)
        assertEquals("Вы — O", vm.uiState.value.humanSymbolLabel)
        assertTrue(vm.uiState.value.isBotThinking)
        assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })
    }

    // --- AC-B21 / EB-08: повторный выбор — no-op ---------------------------

    @Test
    fun `reselecting the same options keeps the board and score`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.MEDIUM))
        vm.click(4)
        advanceUntilIdle()
        val before = vm.uiState.value

        vm.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        vm.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.MEDIUM))
        vm.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.HUMAN))

        assertEquals(before, vm.uiState.value)
    }

    // --- AC-B13: детерминизм от сида --------------------------------------

    @Test
    fun `two view models with the same seed play the same bot move`() = runTest(dispatcher) {
        val handle1 = SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 4242L))
        val handle2 = SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 4242L))
        val first = TicTacToeViewModel(handle1, dispatcher)
        val second = TicTacToeViewModel(handle2, dispatcher)

        first.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        second.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        first.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
        second.onIntent(TicTacToeIntent.FirstMoverSelected(FirstMover.BOT))
        advanceUntilIdle()

        assertEquals(first.uiState.value.board, second.uiState.value.board)
    }

    // --- AC-B10 / AC-B14: победа бота через GameEngine ---------------------

    @Test
    fun `bot wins through GameEngine and the score updates`() = runTest(dispatcher) {
        // X (бот): 0,1; O (человек): 3,4; ход X. HARD обязан выиграть в 2.
        var nearWin = GameState()
        listOf(0, 3, 1, 4).forEach { nearWin = GameEngine.makeMove(nearWin, it) }
        val handle = SavedStateHandle(
            mapOf(
                TicTacToeViewModel.STATE_KEY to nearWin,
                TicTacToeViewModel.MODE_KEY to GameMode.VS_BOT.name,
                TicTacToeViewModel.DIFFICULTY_KEY to BotDifficulty.HARD.name,
                TicTacToeViewModel.FIRST_MOVER_KEY to FirstMover.BOT.name,
                TicTacToeViewModel.SEED_KEY to 7L
            )
        )
        val vm = TicTacToeViewModel(handle, dispatcher)

        assertTrue(vm.uiState.value.isBotThinking)
        advanceUntilIdle()

        assertEquals(RoundStatus.X_WON, vm.uiState.value.status)
        assertEquals(listOf(0, 1, 2), vm.uiState.value.winningLine)
        assertEquals(Score(xWins = 1), vm.uiState.value.score)
        assertEquals(Cell.X, vm.uiState.value.board[2])
        assertFalse(vm.uiState.value.isBotThinking)
    }

    // --- AC-B17 / AC-B18: восстановление ----------------------------------

    @Test
    fun `config board score and seed survive view model recreation`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val first = TicTacToeViewModel(handle, dispatcher)
        first.onIntent(TicTacToeIntent.ModeSelected(GameMode.VS_BOT))
        first.onIntent(TicTacToeIntent.DifficultySelected(BotDifficulty.HARD))
        first.click(0)
        advanceUntilIdle()

        val board = first.uiState.value.board
        val score = first.uiState.value.score
        val seed = handle.get<Long>(TicTacToeViewModel.SEED_KEY)
        assertTrue(seed != null)

        val recreated = TicTacToeViewModel(handle, dispatcher)

        assertEquals(GameMode.VS_BOT, recreated.uiState.value.config.mode)
        assertEquals(BotDifficulty.HARD, recreated.uiState.value.config.difficulty)
        assertEquals(FirstMover.HUMAN, recreated.uiState.value.config.firstMover)
        assertEquals(board, recreated.uiState.value.board)
        assertEquals(score, recreated.uiState.value.score)
        assertEquals(seed, handle.get<Long>(TicTacToeViewModel.SEED_KEY))
    }
}
