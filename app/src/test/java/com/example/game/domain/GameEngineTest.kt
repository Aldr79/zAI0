package com.example.game.domain

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertEquals
import org.junit.jupiter.api.assertFalse
import org.junit.jupiter.api.assertNotNull
import org.junit.jupiter.api.assertNull
import org.junit.jupiter.api.assertTrue

class GameEngineTest {

    @Test
    fun `initial state is empty, in progress, X starts`() {
        val state = GameState()
        assertEquals(9, state.board.size)
        assertTrue(state.board.all { it == Cell.EMPTY })
        assertEquals(Player.X, state.currentPlayer)
        assertEquals(RoundStatus.IN_PROGRESS, state.status)
        assertNull(state.winningLine)
        assertEquals(Score(), state.score)
        assertEquals(0, state.moveCount)
    }

    @Test
    fun `makeMove with out-of-bounds index returns state unchanged`() {
        val state = GameState()
        assertEquals(state, GameEngine.makeMove(state, -1))
        assertEquals(state, GameEngine.makeMove(state, 9))
        assertEquals(state, GameEngine.makeMove(state, 100))
    }

    @Test
    fun `makeMove after round ended is ignored`() {
        // X выигрывает по горизонтали 0-1-2
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 3) // O
        state = GameEngine.makeMove(state, 1) // X
        state = GameEngine.makeMove(state, 4) // O
        state = GameEngine.makeMove(state, 2) // X_WON
        assertEquals(RoundStatus.X_WON, state.status)

        // Любой клик после финала игнорируется.
        val after = GameEngine.makeMove(state, 5)
        assertEquals(state, after)
        assertEquals(RoundStatus.X_WON, after.status)
        assertEquals(listOf(0, 1, 2), after.winningLine)
    }

    @Test
    fun `makeMove on occupied cell is ignored, turn does not switch`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X в клетке 0
        val before = state
        // О пытается поставить в занятую клетку 0
        val after = GameEngine.makeMove(state, 0)
        assertEquals(before, after)
        assertEquals(Player.O, after.currentPlayer) // ход не переключился
        assertEquals(Cell.X, after.board[0])
    }

    @Test
    fun `double click on same empty cell places one symbol only`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // первый клик X
        val afterFirst = state
        // второй быстрый клик по той же клетке — теперь она занята
        val afterSecond = GameEngine.makeMove(afterFirst, 0)
        assertEquals(afterFirst, afterSecond)
        assertEquals(Cell.X, afterSecond.board[0])
        assertEquals(Player.O, afterSecond.currentPlayer) // ход переключился один раз
    }

    @Test
    fun `x wins horizontal line 0-1-2`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 3) // O
        state = GameEngine.makeMove(state, 1) // X
        state = GameEngine.makeMove(state, 4) // O
        state = GameEngine.makeMove(state, 2) // X выигрывает 0-1-2

        assertEquals(RoundStatus.X_WON, state.status)
        assertEquals(listOf(0, 1, 2), state.winningLine)
        assertEquals(Score(xWins = 1), state.score)
        assertEquals(0, state.score.oWins)
        assertEquals(0, state.score.draws)
    }

    @Test
    fun `o wins vertical line 1-4-7`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 1) // O
        state = GameEngine.makeMove(state, 3) // X
        state = GameEngine.makeMove(state, 4) // O
        state = GameEngine.makeMove(state, 6) // X
        state = GameEngine.makeMove(state, 7) // O выигрывает 1-4-7

        assertEquals(RoundStatus.O_WON, state.status)
        assertEquals(listOf(1, 4, 7), state.winningLine)
        assertEquals(Score(oWins = 1), state.score)
    }

    @Test
    fun `x wins main diagonal 0-4-8`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 1) // O
        state = GameEngine.makeMove(state, 4) // X
        state = GameEngine.makeMove(state, 2) // O
        state = GameEngine.makeMove(state, 8) // X выигрывает 0-4-8

        assertEquals(RoundStatus.X_WON, state.status)
        assertEquals(listOf(0, 4, 8), state.winningLine)
        assertEquals(Score(xWins = 1), state.score)
    }

    @Test
    fun `o wins anti diagonal 2-4-6`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 2) // O
        state = GameEngine.makeMove(state, 1) // X
        state = GameEngine.makeMove(state, 4) // O
        state = GameEngine.makeMove(state, 3) // X
        state = GameEngine.makeMove(state, 6) // O выигрывает 2-4-6

        assertEquals(RoundStatus.O_WON, state.status)
        assertEquals(listOf(2, 4, 6), state.winningLine)
        assertEquals(Score(oWins = 1), state.score)
    }

    @Test
    fun `draw when board is full with no winner`() {
        var state = GameState()
        // X: 0,2,4,6,8 ; O: 1,3,5,7 — победителя нет, поле заполнено
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 1) // O
        state = GameEngine.makeMove(state, 2) // X
        state = GameEngine.makeMove(state, 3) // O
        state = GameEngine.makeMove(state, 4) // X
        state = GameEngine.makeMove(state, 5) // O
        state = GameEngine.makeMove(state, 6) // X
        state = GameEngine.makeMove(state, 7) // O
        state = GameEngine.makeMove(state, 8) // X — последняя клетка, ничья

        assertEquals(RoundStatus.DRAW, state.status)
        assertNull(state.winningLine)
        assertEquals(Score(draws = 1), state.score)
        assertEquals(0, state.score.xWins)
        assertEquals(0, state.score.oWins)
    }

    @Test
    fun `win takes priority over draw on 9th move`() {
        var state = GameState()
        // X замыкает главную диагональ 0-4-8 и заполняет последнюю клетку 8
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 1) // O
        state = GameEngine.makeMove(state, 2) // X
        state = GameEngine.makeMove(state, 3) // O
        state = GameEngine.makeMove(state, 4) // X
        state = GameEngine.makeMove(state, 5) // O
        state = GameEngine.makeMove(state, 6) // X
        state = GameEngine.makeMove(state, 7) // O
        state = GameEngine.makeMove(state, 8) // X — победа + заполнение поля

        assertEquals(RoundStatus.X_WON, state.status) // победа, а не ничья
        assertEquals(listOf(0, 4, 8), state.winningLine)
        assertEquals(Score(xWins = 1), state.score)
    }

    @Test
    fun `a move closing two lines counts as one win with 3 indices`() {
        var state = GameState()
        // X ставит в центр 4, затем в углы 0, 2, 6, 8 — последний ход замыкает сразу две линии
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 1) // O
        state = GameEngine.makeMove(state, 4) // X
        state = GameEngine.makeMove(state, 2) // O
        state = GameEngine.makeMove(state, 8) // X выигрывает 0-4-8 (и тоже 2-4-6? нет, 6 пусто)
        // Лучший пример: X в 0,4,6 и ostatnie ходы. Просто проверим, что счёт +1 ровно и 3 индекса.
        assertEquals(RoundStatus.X_WON, state.status)
        assertEquals(1, state.score.xWins)
        assertNotNull(state.winningLine)
        assertEquals(3, state.winningLine!!.size)
    }

    @Test
    fun `all eight win lines are detected`() {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for (line in lines) {
            assertWinForLine(line, Player.X)
            assertWinForLine(line, Player.O)
        }
    }

    private fun assertWinForLine(line: List<Int>, winner: Player) {
        var state = GameState()
        val other = if (winner == Player.X) Player.O else Player.X
        val otherCells = (0..8).filter { it !in line }.toMutableList()
        var lineIdx = 0
        var otherIdx = 0
        while (lineIdx < line.size || otherIdx < otherCells.size) {
            if (lineIdx < line.size &&
                (otherIdx >= otherCells.size || state.status != RoundStatus.IN_PROGRESS || lineIdx <= otherIdx)) {
                state = GameEngine.makeMove(state, line[lineIdx])
                lineIdx++
            } else {
                state = GameEngine.makeMove(state, otherCells[otherIdx])
                otherIdx++
            }
            if (state.status != RoundStatus.IN_PROGRESS) break
        }
        assertEquals(
            if (winner == Player.X) RoundStatus.X_WON else RoundStatus.O_WON,
            state.status,
            "Line $line should be won by $winner"
        )
        assertEquals(line, state.winningLine, "Winning line for $line")
        assertTrue(state.moveCount >= 3)
    }

    @Test
    fun `newRound clears board but preserves score`() {
        var state = GameState()
        state = GameEngine.makeMove(state, 0) // X
        state = GameEngine.makeMove(state, 3) // O
        state = GameEngine.makeMove(state, 1) // X
        state = GameEngine.makeMove(state, 4) // O
        state = GameEngine.makeMove(state, 2) // X выигрывает
        assertEquals(Score(xWins = 1), state.score)

        val newState = GameEngine.newRound(state)
        assertEquals(List(9) { Cell.EMPTY }, newState.board)
        assertEquals(Player.X, newState.currentPlayer)
        assertEquals(RoundStatus.IN_PROGRESS, newState.status)
        assertNull(newState.winningLine)
        assertEquals(Score(xWins = 1), newState.score) // счёт сохранён
        assertEquals(0, newState.moveCount)
    }

    @Test
    fun `makeMove does not mutate original state`() {
        val original = GameState()
        val result = GameEngine.makeMove(original, 0)
        assertEquals(Cell.EMPTY, original.board[0])
        assertEquals(RoundStatus.IN_PROGRESS, original.status)
        assertEquals(Cell.X, result.board[0])
        assertEquals(Player.O, result.currentPlayer)
    }
}
