package com.example.game.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** QA, круг 1 FEAT-02: независимая проверка алгоритмов бота. */
class BotEngineQaDeepTest {

    private fun stateAfter(vararg moves: Int): GameState {
        var s = GameState()
        moves.forEach { s = GameEngine.makeMove(s, it) }
        return s
    }

    private fun hardMove(state: GameState): Int? =
        BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0))

    // --- AC-B12: HARD не проигрывает ни при какой игре человека -------------

    @Test
    fun `HARD as second player never loses against any human sequence`() {
        var terminals = 0
        var draws = 0
        fun explore(state: GameState) {
            if (state.status != RoundStatus.IN_PROGRESS) {
                terminals++
                if (state.status == RoundStatus.DRAW) draws++
                assertNotEquals(
                    RoundStatus.X_WON, state.status,
                    "HARD (O) проиграл человеку: board=${state.board}"
                )
                return
            }
            if (state.currentPlayer == Player.O) {
                val move = hardMove(state)
                assertNotNull(move)
                explore(GameEngine.makeMove(state, move!!))
            } else {
                for (i in 0..8) {
                    if (state.board[i] == Cell.EMPTY) explore(GameEngine.makeMove(state, i))
                }
            }
        }
        explore(GameState())
        // Полный перебор дерева: 569 терминальных партий при детерминированном боте.
        assertTrue(terminals > 400, "перебрано слишком мало партий: $terminals")
        assertTrue(draws > 0, "против оптимального человека должна быть ничья")
    }

    @Test
    fun `HARD as first player never loses against any human sequence`() {
        var terminals = 0
        fun explore(state: GameState) {
            if (state.status != RoundStatus.IN_PROGRESS) {
                terminals++
                assertNotEquals(
                    RoundStatus.O_WON, state.status,
                    "HARD (X) проиграл человеку: board=${state.board}"
                )
                return
            }
            if (state.currentPlayer == Player.X) {
                val move = hardMove(state)
                assertNotNull(move)
                explore(GameEngine.makeMove(state, move!!))
            } else {
                for (i in 0..8) {
                    if (state.board[i] == Cell.EMPTY) explore(GameEngine.makeMove(state, i))
                }
            }
        }
        explore(GameState())
        assertTrue(terminals > 50, "перебрано слишком мало партий: $terminals")
    }

    @Test
    fun `HARD always takes an immediate win when one exists`() {
        // Перебираем все достижимые позиции: если у текущего игрока есть
        // немедленная победа, HARD обязан выбрать именно её.
        fun explore(state: GameState) {
            if (state.status != RoundStatus.IN_PROGRESS) return
            val perspective = state.currentPlayer
            val winningMoves = (0..8).filter { i ->
                state.board[i] == Cell.EMPTY &&
                    GameEngine.makeMove(state, i).status ==
                    if (perspective == Player.X) RoundStatus.X_WON else RoundStatus.O_WON
            }
            val chosen = hardMove(state)
            assertNotNull(chosen)
            if (winningMoves.isNotEmpty()) {
                assertTrue(
                    chosen in winningMoves,
                    "HARD не взял победу: есть $winningMoves, выбран $chosen, board=${state.board}"
                )
            } else if (perspective == Player.O) {
                // Бот обязан блокировать хотя бы одну немедленную победу человека,
                // если она единственная.
                val humanWins = (0..8).filter { i ->
                    state.board[i] == Cell.EMPTY &&
                        GameEngine.makeMove(state, i).status == RoundStatus.X_WON
                }
                if (humanWins.size == 1) {
                    assertEquals(
                        humanWins.single(), chosen,
                        "HARD не заблокировал единственную угрозу, board=${state.board}"
                    )
                }
            }
            for (i in 0..8) {
                if (state.board[i] == Cell.EMPTY) explore(GameEngine.makeMove(state, i))
            }
        }
        explore(GameState())
    }

    // --- AC-B09: MEDIUM — ровно 25% ошибок, иначе оптимум ------------------

    @Test
    fun `MEDIUM mistakes at about 25 percent and otherwise plays HARD move`() {
        val positions = listOf(
            GameState(),
            stateAfter(0, 4),
            stateAfter(0, 4, 8),
            stateAfter(4),
            stateAfter(0, 3, 1, 4)
        )
        var total = 0
        var mistakes = 0
        for (state in positions) {
            val legal = state.board.indices.filter { state.board[it] == Cell.EMPTY }
            val hard = BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0))
            for (seed in 0 until 2000) {
                val probe = Random(seed)
                val mistake = probe.nextFloat() < BotEngine.MEDIUM_MISTAKE_PROBABILITY
                val actual = BotEngine.chooseMove(state, BotDifficulty.MEDIUM, Random(seed))
                assertNotNull(actual)
                assertTrue(actual in legal, "MEDIUM выбрал занятую клетку: $actual")
                if (mistake) {
                    assertEquals(
                        legal[probe.nextInt(legal.size)], actual,
                        "ошибочный ход MEDIUM должен быть равномерно случайным"
                    )
                    mistakes++
                } else {
                    assertEquals(hard, actual, "без ошибки MEDIUM обязан играть оптимально")
                }
                total++
            }
        }
        val rate = mistakes.toDouble() / total
        assertTrue(rate in 0.22..0.28, "доля ошибок MEDIUM = $rate, ожидалось ~0.25")
    }

    @Test
    fun `MEDIUM can miss an immediate win only through its random branch`() {
        val nearWin = stateAfter(0, 3, 1, 4) // X (бот) выигрывает в 2
        var missed = 0
        var taken = 0
        repeat(400) { seed ->
            val probe = Random(seed)
            val mistake = probe.nextFloat() < BotEngine.MEDIUM_MISTAKE_PROBABILITY
            val move = BotEngine.chooseMove(nearWin, BotDifficulty.MEDIUM, Random(seed))
            if (move == 2) taken++ else {
                assertTrue(mistake, "MEDIUM не взял победу без ошибки, seed=$seed")
                missed++
            }
            if (move != 2) assertTrue(mistake)
        }
        assertTrue(taken > 0 && missed > 0)
        assertTrue(missed < taken, "MEDIUM должен чаще играть оптимально")
    }

    // --- AC-B07 / AC-B08: EASY — чистый равномерный случай -----------------

    @Test
    fun `EASY is a uniform legal random draw with no hidden optimality`() {
        val state = GameState()
        val counts = IntArray(9)
        val n = 9000
        repeat(n) { seed ->
            val expected = Random(seed).nextInt(9) // legal == [0..8]
            val actual = BotEngine.chooseMove(state, BotDifficulty.EASY, Random(seed))
            assertEquals(expected, actual, "EASY должен быть чистым случайным ходом, seed=$seed")
            counts[actual!!]++
        }
        val lo = (n / 9.0 * 0.85).toInt()
        val hi = (n / 9.0 * 1.15).toInt()
        assertTrue(counts.all { it in lo..hi }, "распределение EASY не равномерно: ${counts.toList()}")
    }

    @Test
    fun `EASY rarely takes the immediate win`() {
        val nearWin = stateAfter(0, 3, 1, 4) // победа в 2, легальных 5 клеток
        val picks = (0 until 900).map { seed ->
            BotEngine.chooseMove(nearWin, BotDifficulty.EASY, Random(seed))
        }
        val winningPickShare = picks.count { it == 2 }.toDouble() / picks.size
        assertTrue(
            winningPickShare < 0.5,
            "EASY не должен систематически брать победу, доля=$winningPickShare"
        )
    }

    // --- AC-B13: детерминизм ------------------------------------------------

    @Test
    fun `same seed and state give the same move for every level`() {
        val states = listOf(
            GameState(),
            stateAfter(0),
            stateAfter(0, 4, 8),
            stateAfter(4, 0, 8, 2, 6)
        )
        for (state in states) {
            for (difficulty in BotDifficulty.entries) {
                for (seed in 0L until 100L) {
                    val a = BotEngine.chooseMove(state, difficulty, Random(seed))
                    val b = BotEngine.chooseMove(state, difficulty, Random(seed))
                    assertEquals(a, b, "уровень $difficulty, сид $seed, board=${state.board}")
                }
            }
        }
    }

    @Test
    fun `HARD does not depend on the random source at all`() {
        val state = stateAfter(0, 4, 8)
        val reference = BotEngine.chooseMove(state, BotDifficulty.HARD, Random(0))
        for (seed in 0L until 200L) {
            assertEquals(reference, BotEngine.chooseMove(state, BotDifficulty.HARD, Random(seed)))
        }
    }

    @Test
    fun `mixSeed separates first nine bot moves of one game`() {
        val seed = 123456789L
        val mixed = (0..8).map { BotEngine.mixSeed(seed, it) }.toSet()
        assertEquals(9, mixed.size, "микс сида и moveCount не должен давать коллизий внутри игры")
    }

    @Test
    fun `HARD move selection stays well under the 50 ms target`() {
        val positions = listOf(
            GameState(),
            stateAfter(0, 4),
            stateAfter(0, 4, 8),
            stateAfter(4),
            stateAfter(0, 3, 1)
        )
        // Прогрев JIT, затем замер.
        repeat(50) { positions.forEach { BotEngine.chooseMove(it, BotDifficulty.HARD, Random(0)) } }
        val start = System.nanoTime()
        var runs = 0
        repeat(20) {
            positions.forEach {
                BotEngine.chooseMove(it, BotDifficulty.HARD, Random(0))
                runs++
            }
        }
        val avgMs = (System.nanoTime() - start) / 1_000_000.0 / runs
        assertTrue(avgMs < 50.0, "среднее время выбора хода HARD = $avgMs мс")
    }
}
