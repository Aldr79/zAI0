package com.example.game.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * Developer-набор FEAT-02 для [BotEngine] (AC-B07…AC-B13).
 * Чистые функции — без Android и корутин.
 */
class BotEngineTest {

    private fun stateAfter(vararg moves: Int): GameState {
        var state = GameState()
        moves.forEach { state = GameEngine.makeMove(state, it) }
        return state
    }

    // --- AC-B07: ход только в пустую клетку --------------------------------

    @Test
    fun `EASY always picks an empty cell for many seeds`() {
        val state = stateAfter(0, 4, 8)
        repeat(200) { seed ->
            val move = BotEngine.chooseMove(state, BotDifficulty.EASY, Random(seed))
            assertNotNull(move)
            assertEquals(Cell.EMPTY, state.board[move!!])
        }
    }

    @Test
    fun `EASY distribution is not constant`() {
        val state = GameState()
        val picks = (0 until 100).map { seed ->
            BotEngine.chooseMove(state, BotDifficulty.EASY, Random(seed))
        }.toSet()
        assertTrue(picks.size > 1, "EASY должен уметь ходить в разные клетки, было: $picks")
    }

    // --- AC-B08: EASY может пропустить победу -------------------------------

    @Test
    fun `EASY is not required to take an immediate win`() {
        // X (бот) может выиграть в 2, но EASY может выбрать другую клетку.
        val state = stateAfter(0, 3, 1, 4) // X: 0,1; O: 3,4; ход X
        val moves = (0 until 50).map { seed ->
            BotEngine.chooseMove(state, BotDifficulty.EASY, Random(seed))
        }.toSet()
        assertTrue(moves.contains(2), "хотя бы иногда победа берётся")
        assertTrue(moves.size > 1, "но EASY не обязан всегда брать победу")
    }

    // --- AC-B09: MEDIUM — 25% ошибок, иначе оптимум -------------------------

    @Test
    fun `MEDIUM follows random branch when nextFloat is below threshold`() {
        // X может выиграть в 2. Находим сид, где nextFloat() < 0.25, и сверяем
        // результат с собственной репликой последовательности Random.
        var checked = 0
        for (seed in 0 until 200) {
            val state = stateAfter(0, 3, 1, 4)
            val probe = Random(seed)
            if (probe.nextFloat() < BotEngine.MEDIUM_MISTAKE_PROBABILITY) {
                val expected = listOf(2, 5, 6, 7, 8).let { legal ->
                    legal[probe.nextInt(legal.size)]
                }
                val actual = BotEngine.chooseMove(state, BotDifficulty.MEDIUM, Random(seed))
                assertEquals(expected, actual)
                checked++
            }
        }
        assertTrue(checked > 0, "не нашли сид с ошибкой MEDIUM")
    }

    @Test
    fun `MEDIUM plays optimally when nextFloat is above threshold`() {
        var checked = 0
        for (seed in 0 until 200) {
            val state = stateAfter(0, 3, 1, 4)
            val probe = Random(seed)
            if (probe.nextFloat() >= BotEngine.MEDIUM_MISTAKE_PROBABILITY) {
                val actual = BotEngine.chooseMove(state, BotDifficulty.MEDIUM, Random(seed))
                assertEquals(2, actual, "при отсутствии ошибки MEDIUM обязан выиграть")
                checked++
            }
        }
        assertTrue(checked > 0, "не нашли сид без ошибки MEDIUM")
    }

    // --- AC-B10 / AC-B11: HARD берёт победу и блокирует ---------------------

    @Test
    fun `HARD takes the immediate win`() {
        val state = stateAfter(0, 3, 1, 4) // X: 0,1; O: 3,4; ход X
        assertEquals(2, BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0)))
    }

    @Test
    fun `HARD blocks the opponent immediate win`() {
        // X: 0,1; O: 4; ход O — обязан закрыть 2.
        val state = stateAfter(0, 4, 1)
        assertEquals(2, BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0)))
    }

    // --- AC-B12: HARD не проигрывает ---------------------------------------

    @Test
    fun `HARD never loses when moving first against any human line`() {
        // Бот (X) ходит первым, человек перебирает всевозможные ответы.
        val start = GameState()
        val botMove = BotEngine.chooseMove(start, BotDifficulty.HARD, Random(0))!!
        val afterBot = GameEngine.makeMove(start, botMove)

        fun explore(state: GameState) {
            if (state.status != RoundStatus.IN_PROGRESS) {
                assertFalse(state.status == RoundStatus.O_WON, "HARD проиграл: board=${state.board}")
                return
            }
            if (state.currentPlayer == Player.X) {
                // ход бота — всегда оптимальный
                val move = BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0))!!
                explore(GameEngine.makeMove(state, move))
            } else {
                // все ходы человека
                state.board.indices
                    .filter { state.board[it] == Cell.EMPTY }
                    .forEach { explore(GameEngine.makeMove(state, it)) }
            }
        }

        explore(afterBot)
    }

    @Test
    fun `HARD draws as second player against optimal human`() {
        var state = GameState()
        var guard = 0
        while (state.status == RoundStatus.IN_PROGRESS && guard++ < 12) {
            val move = BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0))!!
            state = GameEngine.makeMove(state, move)
        }
        assertEquals(RoundStatus.DRAW, state.status)
    }

    // --- AC-B13: детерминизм ------------------------------------------------

    @Test
    fun `chooseMove is deterministic for the same seed and state`() {
        val state = stateAfter(4, 0, 8)
        BotDifficulty.entries.forEach { difficulty ->
            repeat(20) { seed ->
                val first = BotEngine.chooseMove(state, difficulty, Random(seed))
                val second = BotEngine.chooseMove(state, difficulty, Random(seed))
                assertEquals(first, second, "уровень $difficulty, сид $seed")
            }
        }
    }

    // --- Завершённый раунд: null -------------------------------------------

    @Test
    fun `chooseMove returns null when the round is over`() {
        val won = stateAfter(0, 3, 1, 4, 2)
        BotDifficulty.entries.forEach { difficulty ->
            assertNull(BotEngine.chooseMove(won, difficulty, Random(1)))
        }
    }

    // --- Сид ---------------------------------------------------------------

    @Test
    fun `mixSeed is deterministic and move-dependent`() {
        assertEquals(42L * 31 + 3, BotEngine.mixSeed(42L, 3))
        assertEquals(BotEngine.mixSeed(7L, 2), BotEngine.mixSeed(7L, 2))
        assertTrue(BotEngine.mixSeed(7L, 2) != BotEngine.mixSeed(7L, 3))
    }
}
