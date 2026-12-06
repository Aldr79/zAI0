package com.example.game.domain

object GameEngine {
    /**
     * Фиксированный порядок 8 выигрышных линий.
     * При проверке линии проходятся в указанном порядке; первая найденная линия становится winningLine.
     * Это гарантирует детерминизм, если ход одновременно закрывает две линии: одна победа, счёт +1.
     */
    val WIN_LINES = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), // горизонтали
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), // вертикали
        listOf(0, 4, 8), listOf(2, 4, 6)                   // диагонали
    )

    /**
     * Чистая функция: применяет ход игрока к состоянию, возвращает новую неизменяемую копию.
     * Исходное состояние не мутируется.
     */
    fun makeMove(state: GameState, index: Int): GameState {
        // 1. Индекс вне диапазона — защита домена.
        if (index !in 0..8) return state
        // 2. Раунд уже завершён — ходы игнорируются.
        if (state.status != RoundStatus.IN_PROGRESS) return state
        // 3. Клетка занята — игнорируется синхронно в редьюсере.
        if (state.board[index] != Cell.EMPTY) return state

        val newBoard = state.board.toMutableList()
        newBoard[index] = if (state.currentPlayer == Player.X) Cell.X else Cell.O
        val cell = newBoard[index]
        val newMoveCount = state.moveCount + 1

        // Проверка победы: первая по порядку WIN_LINES.
        val winningLine = WIN_LINES.firstOrNull { line ->
            line.all { newBoard[it] == cell }
        }

        return when {
            // Есть линия — победа. Приоритет победы над ничьей (даже на 9-м ходу).
            winningLine != null -> {
                val newScore = if (state.currentPlayer == Player.X) {
                    state.score.copy(xWins = state.score.xWins + 1)
                } else {
                    state.score.copy(oWins = state.score.oWins + 1)
                }
                state.copy(
                    board = newBoard,
                    currentPlayer = state.currentPlayer.opponent(),
                    status = if (state.currentPlayer == Player.X) RoundStatus.X_WON else RoundStatus.O_WON,
                    winningLine = winningLine,
                    score = newScore,
                    moveCount = newMoveCount
                )
            }
            // Линии нет, но поле заполнено — ничья.
            newMoveCount == 9 -> state.copy(
                board = newBoard,
                currentPlayer = state.currentPlayer.opponent(),
                status = RoundStatus.DRAW,
                winningLine = null,
                score = state.score.copy(draws = state.score.draws + 1),
                moveCount = newMoveCount
            )
            // Игра продолжается.
            else -> state.copy(
                board = newBoard,
                currentPlayer = state.currentPlayer.opponent(),
                status = RoundStatus.IN_PROGRESS,
                winningLine = null,
                score = state.score,
                moveCount = newMoveCount
            )
        }
    }

    /**
     * Начинает новый раунд: очищает поле, первый ходит X, счёт сохраняется.
     */
    fun newRound(state: GameState): GameState =
        state.copy(
            board = List(9) { Cell.EMPTY },
            currentPlayer = Player.X,
            status = RoundStatus.IN_PROGRESS,
            winningLine = null,
            moveCount = 0,
            score = state.score
        )
}

/** Соперник символа. Публичный, чтобы presentation/бот не дублировали логику. */
fun Player.opponent(): Player = if (this == Player.X) Player.O else Player.X
