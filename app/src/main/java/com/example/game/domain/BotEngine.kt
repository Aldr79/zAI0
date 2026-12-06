package com.example.game.domain

import kotlin.random.Random

/**
 * Чистый движок выбора хода бота.
 *
 * Контракт: возвращает только индекс пустой клетки, `null` — если ходов нет
 * (раунд завершён или поле заполнено). Не мутирует [state] и не зависит от
 * времени/устройства. Бот ходит тем же `GameEngine.makeMove`, что и человек.
 */
object BotEngine {

    /** Вероятность «человеческой ошибки» на MEDIUM. */
    const val MEDIUM_MISTAKE_PROBABILITY = 0.25f

    /** Задержка «Бот думает…», одинаковая для всех уровней (удобно тестировать). */
    const val BOT_THINK_DELAY_MS = 600L

    private const val WIN_SCORE = 10
    private const val SEED_FACTOR = 31L

    /** Детерминированный микс сида и номера хода: `seed * 31 + moveCount`. */
    fun mixSeed(seed: Long, moveCount: Int): Long = seed * SEED_FACTOR + moveCount

    /**
     * Возвращает индекс клетки 0..8 или `null`, если ходов нет.
     * Перспектива бота — текущий игрок [GameState.currentPlayer].
     */
    fun chooseMove(
        state: GameState,
        difficulty: BotDifficulty,
        random: Random
    ): Int? {
        if (state.status != RoundStatus.IN_PROGRESS) return null
        val legal = state.board.indices.filter { state.board[it] == Cell.EMPTY }
        if (legal.isEmpty()) return null

        return when (difficulty) {
            BotDifficulty.EASY -> legal[random.nextInt(legal.size)]

            BotDifficulty.MEDIUM ->
                if (random.nextFloat() < MEDIUM_MISTAKE_PROBABILITY) {
                    legal[random.nextInt(legal.size)]
                } else {
                    optimalMove(state)
                }

            BotDifficulty.HARD -> optimalMove(state)
        }
    }

    /**
     * Полный минимакс (alpha-beta) для текущего игрока.
     * Tie-break — наименьший индекс: перебор 0..8 и строгий `>`.
     */
    private fun optimalMove(state: GameState): Int {
        val perspective = state.currentPlayer
        var bestIndex = -1
        var bestScore = Int.MIN_VALUE
        var alpha = Int.MIN_VALUE

        for (index in 0..8) {
            if (state.board[index] != Cell.EMPTY) continue
            val score = minimax(
                state = GameEngine.makeMove(state, index),
                perspective = perspective,
                depth = 1,
                alphaStart = alpha,
                betaStart = Int.MAX_VALUE
            )
            if (score > bestScore) {
                bestScore = score
                bestIndex = index
            }
            if (score > alpha) alpha = score
        }
        return bestIndex
    }

    private fun minimax(
        state: GameState,
        perspective: Player,
        depth: Int,
        alphaStart: Int,
        betaStart: Int
    ): Int {
        when (state.status) {
            RoundStatus.X_WON ->
                return if (perspective == Player.X) WIN_SCORE - depth else -WIN_SCORE + depth
            RoundStatus.O_WON ->
                return if (perspective == Player.O) WIN_SCORE - depth else -WIN_SCORE + depth
            RoundStatus.DRAW -> return 0
            RoundStatus.IN_PROGRESS -> Unit
        }

        var alpha = alphaStart
        var beta = betaStart
        val maximizing = state.currentPlayer == perspective
        var best = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE

        for (index in 0..8) {
            if (state.board[index] != Cell.EMPTY) continue
            val score = minimax(
                state = GameEngine.makeMove(state, index),
                perspective = perspective,
                depth = depth + 1,
                alphaStart = alpha,
                betaStart = beta
            )
            if (maximizing) {
                if (score > best) best = score
                if (best > alpha) alpha = best
            } else {
                if (score < best) best = score
                if (best < beta) beta = best
            }
            if (alpha >= beta) break
        }
        return best
    }
}
