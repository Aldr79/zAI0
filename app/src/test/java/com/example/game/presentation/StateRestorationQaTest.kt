package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.game.domain.RoundStatus
import com.example.game.domain.Score
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.lang.reflect.Modifier

/**
 * QA, круг 3: проверка AC-17/AC-18 (переживание пересоздания и process death)
 * на реальном механизме восстановления, а не по факту наличия `viewModel()`.
 *
 * Механизм рантайма: `SavedStateHandle` складывает значения в Map, `SavedStateRegistry`
 * сериализует их в Bundle, а `SavedStateViewModelFactory` при новом старте процесса
 * создаёт `SavedStateHandle(restoredMap)` и передаёт его в конструктор ViewModel.
 * Здесь воспроизводится ровно этот путь: Map «уцелевших» значений -> новый handle -> новый VM.
 */
class StateRestorationQaTest {

    /** Имитация process death: остаётся только карта сохранённых значений. */
    private fun afterProcessDeath(handle: SavedStateHandle): TicTacToeViewModel {
        val saved = handle.keys().associateWith { key -> handle.get<Any?>(key) }
        return TicTacToeViewModel(SavedStateHandle(saved))
    }

    private fun TicTacToeViewModel.play(vararg cells: Int) {
        cells.forEach { onIntent(TicTacToeIntent.CellClicked(it)) }
    }

    @Test
    fun `AC-18 board win and score survive process death`() {
        val handle = SavedStateHandle()
        val vm = TicTacToeViewModel(handle)
        // X: 0,1,2 — победа по верхней горизонтали, O: 3,4.
        vm.play(0, 3, 1, 4, 2)

        assertEquals(RoundStatus.X_WON, vm.uiState.value.status)
        val before = vm.uiState.value

        val restored = afterProcessDeath(handle)

        assertEquals(before, restored.uiState.value, "восстановленное состояние должно совпасть")
        assertEquals(RoundStatus.X_WON, restored.uiState.value.status)
        assertEquals(listOf(0, 1, 2), restored.uiState.value.winningLine)
        assertEquals(1, restored.uiState.value.score.xWins)
        assertEquals("Победил X!", restored.uiState.value.turnText)
        // После восстановления поле заблокировано до «Новая игра» (AC-06).
        restored.onIntent(TicTacToeIntent.CellClicked(8))
        assertEquals(before, restored.uiState.value)
    }

    @Test
    fun `AC-18 accumulated score survives process death and is kept by new round`() {
        val handle = SavedStateHandle()
        val vm = TicTacToeViewModel(handle)
        vm.play(0, 3, 1, 4, 2)          // раунд 1: победа X
        vm.onIntent(TicTacToeIntent.NewGameClicked)
        // раунд 2: ничья 0,1,2,3,5,4,6,8,7
        vm.play(0, 1, 2, 3, 5, 4, 6, 8, 7)

        assertEquals(RoundStatus.DRAW, vm.uiState.value.status)
        val before = vm.uiState.value

        val restored = afterProcessDeath(handle)

        assertEquals(before, restored.uiState.value)
        assertEquals(Score(xWins = 1, oWins = 0, draws = 1), restored.uiState.value.score)
        assertEquals("Ничья!", restored.uiState.value.turnText)

        restored.onIntent(TicTacToeIntent.NewGameClicked)
        assertEquals(Score(xWins = 1, oWins = 0, draws = 1), restored.uiState.value.score)
        assertEquals(RoundStatus.IN_PROGRESS, restored.uiState.value.status)
        assertEquals("Ход: X", restored.uiState.value.turnText)
    }

    @Test
    fun `AC-18 state is actually written to the handle on every intent`() {
        val handle = SavedStateHandle()
        val vm = TicTacToeViewModel(handle)
        vm.play(4)

        assertEquals(setOf("tictactoe_game_state"), handle.keys())
        val saved = handle.get<com.example.game.domain.GameState>("tictactoe_game_state")
        assertNotNull(saved)
        assertEquals(1, saved!!.moveCount)
        assertEquals(4, saved.board.indexOfFirst { it != com.example.game.domain.Cell.EMPTY })
    }

    @Test
    fun `AC-18 view model has the SavedStateHandle constructor required by the Activity factory`() {
        // ComponentActivity.defaultViewModelProviderFactory = SavedStateViewModelFactory,
        // она ищет публичный конструктор (SavedStateHandle) — именно его использует MainActivity.
        val ctor = TicTacToeViewModel::class.java.constructors.firstOrNull {
            it.parameterTypes.contentEquals(arrayOf(SavedStateHandle::class.java))
        }
        assertNotNull(ctor, "нужен публичный конструктор TicTacToeViewModel(SavedStateHandle)")
        assertFalse(Modifier.isPrivate(ctor!!.modifiers))
    }
}
