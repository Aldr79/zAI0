package com.example.game.domain

import java.io.Serializable

enum class Player {
    X, O
}

enum class Cell {
    EMPTY, X, O
}

enum class RoundStatus {
    IN_PROGRESS, X_WON, O_WON, DRAW
}

val RoundStatus.isWon: Boolean
    get() = this == RoundStatus.X_WON || this == RoundStatus.O_WON

data class Score(
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0
) : Serializable

data class GameState(
    val board: List<Cell> = List(9) { Cell.EMPTY },
    val currentPlayer: Player = Player.X,
    val status: RoundStatus = RoundStatus.IN_PROGRESS,
    val winningLine: List<Int>? = null,
    val score: Score = Score(),
    val moveCount: Int = 0
) : Serializable
