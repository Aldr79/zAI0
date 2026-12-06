package com.example.game.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * QA-набор для домена FEAT-01 (`docs/SPEC_core_gameplay.md`, §3 и §7).
 * Каждый тест ссылается на ID критерия приёмки (AC-*).
 * Домен не имеет Android/Compose-зависимостей, поэтому набор чистый JVM (JUnit 5).
 */
class GameEngineQaTest {

    private fun play(vararg indices: Int): GameState =
        indices.fold(GameState()) { state, index -> GameEngine.makeMove(state, index) }

    // --- AC-01: стартовое состояние -------------------------------------

    @Test
    fun `AC-01 initial state is an empty 3x3 board, X to move, zero score`() {
        val state = GameState()

        assertEquals(9, state.board.size, "поле должно содержать ровно 9 клеток")
        assertTrue(state.board.all { it == Cell.EMPTY }, "все клетки пустые")
        assertEquals(Player.X, state.currentPlayer, "первыми ходят X")
        assertEquals(RoundStatus.IN_PROGRESS, state.status)
        assertNull(state.winningLine)
        assertEquals(Score(0, 0, 0), state.score)
        assertEquals(0, state.moveCount)
    }

    // --- AC-02 / AC-03: ходы и смена игрока ------------------------------

    @Test
    fun `AC-02 X move to cell 0 places X, switches turn to O, keeps score`() {
        val state = GameEngine.makeMove(GameState(), 0)

        assertEquals(Cell.X, state.board[0])
        assertEquals(Player.O, state.currentPlayer)
        assertEquals(Score(), state.score, "счёт не меняется на обычном ходу")
        assertEquals(RoundStatus.IN_PROGRESS, state.status)
        assertEquals(1, state.moveCount)
    }

    @Test
    fun `AC-03 O move to cell 4 places O and returns turn to X`() {
        val state = play(0, 4)

        assertEquals(Cell.X, state.board[0])
        assertEquals(Cell.O, state.board[4])
        assertEquals(Player.X, state.currentPlayer)
        assertEquals(Score(), state.score)
        assertEquals(2, state.moveCount)
    }

    // --- AC-04: занятая клетка -------------------------------------------

    @Test
    fun `AC-04 click on occupied cell is ignored and turn does not switch`() {
        val before = play(0) // X в клетке 0, ход O
        val after = GameEngine.makeMove(before, 0)

        assertEquals(before, after, "состояние не должно меняться")
        assertEquals(Cell.X, after.board[0])
        assertEquals(Player.O, after.currentPlayer, "ход остаётся у O")
    }

    // --- AC-05 / E-02: дабл-клик -----------------------------------------

    @Test
    fun `AC-05 double click on the same empty cell places exactly one symbol`() {
        val first = GameEngine.makeMove(GameState(), 0)
        val second = GameEngine.makeMove(first, 0)

        assertEquals(first, second)
        assertEquals(Cell.X, second.board[0])
        assertEquals(Player.O, second.currentPlayer, "ход переключился ровно один раз")
        assertEquals(1, second.moveCount)
    }

    // --- AC-06 / E-03: блокировка после финала ---------------------------

    @Test
    fun `AC-06 clicks on any cell after a win change nothing`() {
        val won = play(0, 3, 1, 4, 2) // X: 0-1-2
        assertEquals(RoundStatus.X_WON, won.status)
        val scoreBefore = won.score

        for (index in 0..8) {
            if (won.board[index] == Cell.EMPTY) {
                assertEquals(won, GameEngine.makeMove(won, index), "ход в пустую клетку $index после победы")
            }
        }
        assertEquals(scoreBefore, won.score)
        assertEquals(RoundStatus.X_WON, won.status)
    }

    @Test
    fun `AC-06 clicks after a draw change nothing`() {
        val drawn = play(0, 1, 2, 3, 5, 4, 6, 8, 7)
        assertEquals(RoundStatus.DRAW, drawn.status)

        val after = GameEngine.makeMove(drawn, 0)
        assertEquals(drawn, after)
    }

    // --- AC-07…AC-10: победы по всем 8 линиям и обоим игрокам ------------

    @Test
    fun `AC-07 horizontal win for X on 0-1-2`() {
        val state = play(0, 3, 1, 4, 2)

        assertEquals(RoundStatus.X_WON, state.status)
        assertEquals(listOf(0, 1, 2), state.winningLine)
        assertEquals(Score(xWins = 1), state.score, "победа X ровно +1")
        assertEquals(Player.O, state.currentPlayer, "currentPlayer — тот, кто ходил бы следующим")
    }

    @Test
    fun `AC-08 vertical win for O on 1-4-7`() {
        // X: 0,2,3 ; O: 1,4,7 — O замыкает вертикаль последним ходом
        val state = play(0, 1, 2, 4, 3, 7)

        assertEquals(RoundStatus.O_WON, state.status)
        assertEquals(listOf(1, 4, 7), state.winningLine)
        assertEquals(Score(oWins = 1), state.score)
    }

    @Test
    fun `AC-09 main diagonal win for X on 0-4-8`() {
        val state = play(0, 1, 4, 2, 8)

        assertEquals(RoundStatus.X_WON, state.status)
        assertEquals(listOf(0, 4, 8), state.winningLine)
        assertEquals(Score(xWins = 1), state.score)
    }

    @Test
    fun `AC-10 anti diagonal win for O on 2-4-6`() {
        val state = play(0, 2, 1, 4, 3, 6)

        assertEquals(RoundStatus.O_WON, state.status)
        assertEquals(listOf(2, 4, 6), state.winningLine)
        assertEquals(Score(oWins = 1), state.score)
    }

    @Test
    fun `AC-07 AC-08 AC-09 AC-10 all eight WIN_LINES are detected for both players`() {
        for (line in GameEngine.WIN_LINES) {
            val xWin = winWithLine(line, Player.X)
            assertEquals(RoundStatus.X_WON, xWin.status, "X должен победить по линии $line")
            assertEquals(line, xWin.winningLine, "winningLine для X по $line")
            assertEquals(Score(xWins = 1), xWin.score, "счёт X после победы по $line")

            val oWin = winWithLine(line, Player.O)
            assertEquals(RoundStatus.O_WON, oWin.status, "O должен победить по линии $line")
            assertEquals(line, oWin.winningLine, "winningLine для O по $line")
            assertEquals(Score(oWins = 1), oWin.score, "счёт O после победы по $line")
        }
    }

    // --- AC-11 / AC-12 / AC-13: ничья и приоритет победы -----------------

    @Test
    fun `AC-11 full board without a line is a draw`() {
        // X: 0,2,5,6,7 ; O: 1,3,4,8 — ни одной линии
        val state = play(0, 1, 2, 3, 5, 4, 6, 8, 7)

        assertEquals(RoundStatus.DRAW, state.status)
        assertNull(state.winningLine)
        assertEquals(Score(draws = 1), state.score)
        assertEquals(0, state.score.xWins)
        assertEquals(0, state.score.oWins)
    }

    @Test
    fun `AC-12 draw is not declared before the board is full`() {
        // 8 ходов — раунд ещё идёт
        val afterEight = play(0, 1, 2, 3, 5, 4, 6, 8)
        assertEquals(RoundStatus.IN_PROGRESS, afterEight.status, "на 8 клетках ничьей быть не может")
        assertEquals(8, afterEight.moveCount)

        val afterNine = GameEngine.makeMove(afterEight, 7)
        assertEquals(RoundStatus.DRAW, afterNine.status)
        assertEquals(9, afterNine.moveCount)
    }

    @Test
    fun `AC-13 win has priority over draw on the ninth move`() {
        // X: 0,4,1,3 + 8 — линия 0-4-8 замыкается девятым ходом, поле заполняется полностью
        val state = play(0, 2, 4, 5, 1, 6, 3, 7, 8)

        assertEquals(9, state.moveCount)
        assertTrue(state.board.none { it == Cell.EMPTY }, "поле заполнено")
        assertEquals(RoundStatus.X_WON, state.status, "победа, а не ничья")
        assertEquals(listOf(0, 4, 8), state.winningLine)
        assertEquals(Score(xWins = 1), state.score)
        assertEquals(0, state.score.draws)
    }

    // --- AC-14 / E-09: двойная линия одним ходом ------------------------

    @Test
    fun `AC-14 move closing two lines counts as one win with exactly three indices`() {
        // X: 0,2,6,8 + центр 4 закрывает и 0-4-8, и 2-4-6
        val state = play(0, 1, 2, 3, 6, 5, 8, 7, 4)

        assertEquals(RoundStatus.X_WON, state.status)
        assertEquals(1, state.score.xWins, "счёт победителя ровно +1")
        assertNotNull(state.winningLine)
        assertEquals(3, state.winningLine!!.size, "winningLine содержит ровно 3 индекса")
        assertEquals(
            listOf(0, 4, 8),
            state.winningLine,
            "первая по порядку WIN_LINES линия из двух закрытых"
        )
    }

    // --- AC-15 / AC-16: «Новая игра» и накопление счёта -----------------

    @Test
    fun `AC-15 new game in the middle of a round clears board, keeps score`() {
        val midRound = GameState(
            board = listOf(
                Cell.X, Cell.EMPTY, Cell.EMPTY,
                Cell.O, Cell.EMPTY, Cell.EMPTY,
                Cell.EMPTY, Cell.EMPTY, Cell.EMPTY
            ),
            currentPlayer = Player.X,
            score = Score(xWins = 1, oWins = 0, draws = 1),
            moveCount = 2
        )

        val fresh = GameEngine.newRound(midRound)

        assertEquals(List(9) { Cell.EMPTY }, fresh.board)
        assertEquals(Player.X, fresh.currentPlayer)
        assertEquals(RoundStatus.IN_PROGRESS, fresh.status)
        assertNull(fresh.winningLine)
        assertEquals(0, fresh.moveCount)
        assertEquals(Score(xWins = 1, oWins = 0, draws = 1), fresh.score, "счёт сохраняется")
    }

    @Test
    fun `AC-16 score accumulates a win and a draw across rounds`() {
        val win = play(0, 3, 1, 4, 2)              // победа X
        assertEquals(Score(xWins = 1), win.score)

        val nextRound = GameEngine.newRound(win)
        // порядок ходов из AC-11
        val draw = listOf(0, 1, 2, 3, 5, 4, 6, 8, 7)
            .fold(nextRound) { s, index -> GameEngine.makeMove(s, index) }
        assertEquals(RoundStatus.DRAW, draw.status)

        val afterNewRound = GameEngine.newRound(draw)
        assertEquals(Score(xWins = 1, oWins = 0, draws = 1), afterNewRound.score)
    }

    // --- E-11 / неизменяемость / счёт -----------------------------------

    @Test
    fun `E-11 out of range index returns the same state without exceptions`() {
        val state = play(0, 4)

        assertEquals(state, GameEngine.makeMove(state, -1))
        assertEquals(state, GameEngine.makeMove(state, 9))
        assertEquals(state, GameEngine.makeMove(state, Int.MAX_VALUE))
        assertEquals(state, GameEngine.makeMove(state, Int.MIN_VALUE))
    }

    @Test
    fun `E-01 makeMove never mutates the source state`() {
        val original = GameState()

        val next = GameEngine.makeMove(original, 4)

        assertEquals(List(9) { Cell.EMPTY }, original.board, "исходное поле не изменилось")
        assertEquals(0, original.moveCount)
        assertEquals(Cell.X, next.board[4])
    }

    @Test
    fun `newRound keeps Score identity and does not reset wins`() {
        val state = GameState(
            score = Score(xWins = 2, oWins = 3, draws = 4),
            board = List(9) { Cell.X },
            moveCount = 9,
            status = RoundStatus.DRAW
        )

        val fresh = GameEngine.newRound(state)

        assertEquals(Score(xWins = 2, oWins = 3, draws = 4), fresh.score)
        assertEquals(RoundStatus.IN_PROGRESS, fresh.status)
    }

    // --- helpers ---------------------------------------------------------

    /**
     * Собирает победу по конкретной линии для указанного игрока.
     * Соперник занимает «безопасные» клетки, которые не образуют линию.
     */
    private fun winWithLine(line: List<Int>, winner: Player): GameState {
        val others = (0..8).filter { it !in line }
        val opponentCells = listOf(others[0], others[2], others[5])
        var state = GameState()

        repeat(3) { i ->
            if (winner == Player.X) {
                state = GameEngine.makeMove(state, line[i])
                if (i < 2) state = GameEngine.makeMove(state, opponentCells[i])
            } else {
                state = GameEngine.makeMove(state, opponentCells[i])
                state = GameEngine.makeMove(state, line[i])
            }
        }
        return state
    }
}
