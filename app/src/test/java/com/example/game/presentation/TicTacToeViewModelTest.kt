package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.game.domain.Cell
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus
import com.example.game.domain.Score
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * QA-набор для presentation-слоя FEAT-01: MVI-интенты, строки статуса,
 * сохранение состояния через SavedStateHandle (AC-15…AC-18).
 */
class TicTacToeViewModelTest {

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        TicTacToeViewModel(handle)

    private fun TicTacToeViewModel.click(index: Int) =
        onIntent(TicTacToeIntent.CellClicked(index))

    private fun TicTacToeViewModel.newGame() =
        onIntent(TicTacToeIntent.NewGameClicked)

    // --- AC-01: стартовое состояние -------------------------------------

    @Test
    fun `AC-01 uiState starts empty with X turn and zero score`() {
        val state = viewModel().uiState.value

        assertTrue(state.board.all { it == Cell.EMPTY })
        assertEquals(Player.X, state.currentPlayer)
        assertEquals(RoundStatus.IN_PROGRESS, state.status)
        assertEquals(Score(), state.score)
        assertEquals("Ход: X", state.turnText)
    }

    // --- AC-02 / AC-03: интенты и смена хода -----------------------------

    @Test
    fun `AC-02 cell click places X and switches the turn to O`() {
        val vm = viewModel()

        vm.click(0)

        assertEquals(Cell.X, vm.uiState.value.board[0])
        assertEquals(Player.O, vm.uiState.value.currentPlayer)
        assertEquals("Ход: O", vm.uiState.value.turnText)
        assertEquals(Score(), vm.uiState.value.score)
    }

    // --- AC-04 / AC-05: игнор занятой клетки ------------------------------

    @Test
    fun `AC-04 second click on an occupied cell does not change state or turn`() {
        val vm = viewModel()
        vm.click(0)
        val before = vm.uiState.value

        vm.click(0)

        assertEquals(before, vm.uiState.value)
        assertEquals(Cell.X, vm.uiState.value.board[0])
        assertEquals("Ход: O", vm.uiState.value.turnText)
    }

    @Test
    fun `AC-05 two quick clicks on the same cell place one symbol`() {
        val vm = viewModel()

        vm.click(4)
        vm.click(4)

        assertEquals(Cell.X, vm.uiState.value.board[4])
        assertEquals(Player.O, vm.uiState.value.currentPlayer)
        assertEquals(1, vm.uiState.value.moveCount)
    }

    @Test
    fun `E-11 out of range cell index is ignored`() {
        val vm = viewModel()
        val before = vm.uiState.value

        vm.click(9)
        vm.click(-1)

        assertEquals(before, vm.uiState.value)
    }

    // --- AC-07 / AC-11: строки статуса -----------------------------------

    @Test
    fun `AC-07 turnText shows the X win and keeps the score`() {
        val vm = viewModel()

        vm.click(0); vm.click(3)
        vm.click(1); vm.click(4)
        vm.click(2)

        assertEquals(RoundStatus.X_WON, vm.uiState.value.status)
        assertEquals("Победил X!", vm.uiState.value.turnText)
        assertEquals(Score(xWins = 1), vm.uiState.value.score)
    }

    @Test
    fun `AC-11 turnText shows the draw`() {
        val vm = viewModel()

        listOf(0, 1, 2, 3, 5, 4, 6, 8, 7).forEach { vm.click(it) }

        assertEquals(RoundStatus.DRAW, vm.uiState.value.status)
        assertEquals("Ничья!", vm.uiState.value.turnText)
        assertEquals(Score(draws = 1), vm.uiState.value.score)
    }

    // --- AC-15: «Новая игра» сохраняет счёт ------------------------------

    @Test
    fun `AC-15 new game clears the board but keeps the accumulated score`() {
        val vm = viewModel()
        vm.click(0); vm.click(3); vm.click(1); vm.click(4); vm.click(2) // победа X
        assertEquals(Score(xWins = 1), vm.uiState.value.score)

        vm.newGame()

        assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })
        assertEquals(Player.X, vm.uiState.value.currentPlayer)
        assertEquals(RoundStatus.IN_PROGRESS, vm.uiState.value.status)
        assertEquals("Ход: X", vm.uiState.value.turnText)
        assertEquals(Score(xWins = 1), vm.uiState.value.score)
        assertEquals(0, vm.uiState.value.moveCount)
    }

    // --- AC-17 / AC-18: восстановление состояния -------------------------

    @Test
    fun `AC-17 pending round survives view model recreation via the same SavedStateHandle`() {
        val handle = SavedStateHandle()
        val first = viewModel(handle)
        first.click(0)
        first.click(4)
        first.click(8)

        val recreated = viewModel(handle)
        val restored = recreated.uiState.value

        assertEquals(Player.O, restored.currentPlayer)
        assertEquals("Ход: O", restored.turnText)
        assertEquals(Cell.X, restored.board[0])
        assertEquals(Cell.O, restored.board[4])
        assertEquals(Cell.X, restored.board[8])
        assertEquals(3, restored.moveCount)
    }

    @Test
    fun `AC-17 finished round with a winning line survives recreation`() {
        val handle = SavedStateHandle()
        val first = viewModel(handle)
        first.click(0); first.click(3); first.click(1); first.click(4); first.click(2)

        val recreated = viewModel(handle)
        val restored = recreated.uiState.value

        assertEquals(RoundStatus.X_WON, restored.status)
        assertEquals(listOf(0, 1, 2), restored.winningLine)
        assertEquals("Победил X!", restored.turnText)
        assertEquals(Score(xWins = 1), restored.score)
    }

    @Test
    fun `AC-18 score is restored from SavedStateHandle`() {
        val handle = SavedStateHandle()
        val first = viewModel(handle)
        first.click(0); first.click(3); first.click(1); first.click(4); first.click(2)
        first.newGame()
        first.click(0); first.click(1); first.click(2)
        first.click(3); first.click(5); first.click(4)
        first.click(6); first.click(8); first.click(7) // ничья

        val restored = viewModel(handle).uiState.value

        assertEquals(Score(xWins = 1, oWins = 0, draws = 1), restored.score)
    }

    @Test
    fun `AC-16 score accumulates after several rounds started with new game`() {
        val vm = viewModel()
        vm.click(0); vm.click(3); vm.click(1); vm.click(4); vm.click(2) // победа X
        vm.newGame()
        listOf(0, 1, 2, 3, 5, 4, 6, 8, 7).forEach { vm.click(it) } // ничья
        vm.newGame()

        assertEquals(Score(xWins = 1, oWins = 0, draws = 1), vm.uiState.value.score)
        assertTrue(vm.uiState.value.board.all { it == Cell.EMPTY })
    }
}
