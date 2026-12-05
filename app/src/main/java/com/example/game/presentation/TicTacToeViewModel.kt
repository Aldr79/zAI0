package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.game.domain.Cell
import com.example.game.domain.GameEngine
import com.example.game.domain.GameState
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus
import com.example.game.domain.Score
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TicTacToeViewModel(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(TicTacToeUiState())
    val uiState: StateFlow<TicTacToeUiState> = _uiState.asStateFlow()

    init {
        val saved = savedStateHandle[STATE_KEY] ?: GameState()
        _uiState.value = TicTacToeUiState.fromGameState(saved)
        savedStateHandle[STATE_KEY] = saved
    }

    fun onIntent(intent: TicTacToeIntent) {
        val newState = when (intent) {
            is TicTacToeIntent.CellClicked ->
                GameEngine.makeMove(_uiState.value.toGameState(), intent.index)
            TicTacToeIntent.NewGameClicked ->
                GameEngine.newRound(_uiState.value.toGameState())
        }
        _uiState.value = TicTacToeUiState.fromGameState(newState)
        savedStateHandle[STATE_KEY] = newState
    }

    class Factory(
        private val savedStateHandle: SavedStateHandle
    ) : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return TicTacToeViewModel(savedStateHandle) as T
        }
    }

    companion object {
        private const val STATE_KEY = "tictactoe_game_state"
    }
}

/**
 * Модель состояния UI — зеркало GameState с вычисляемыми строками для отображения.
 */
data class TicTacToeUiState(
    val board: List<Cell> = List(9) { Cell.EMPTY },
    val currentPlayer: Player = Player.X,
    val status: RoundStatus = RoundStatus.IN_PROGRESS,
    val winningLine: List<Int>? = null,
    val score: Score = Score(),
    val moveCount: Int = 0
) {
    val turnText: String
        get() = when (status) {
            RoundStatus.IN_PROGRESS -> "Ход: ${if (currentPlayer == Player.X) "X" else "O"}"
            RoundStatus.X_WON -> "Победил X!"
            RoundStatus.O_WON -> "Победил O!"
            RoundStatus.DRAW -> "Ничья!"
        }

    fun toGameState(): GameState =
        GameState(board, currentPlayer, status, winningLine, score, moveCount)

    companion object {
        fun fromGameState(state: GameState): TicTacToeUiState =
            TicTacToeUiState(
                board = state.board,
                currentPlayer = state.currentPlayer,
                status = state.status,
                winningLine = state.winningLine,
                score = state.score,
                moveCount = state.moveCount
            )
    }
}

/**
 * Интенты пользовательского действия.
 */
sealed class TicTacToeIntent {
    data class CellClicked(val index: Int) : TicTacToeIntent()
    object NewGameClicked : TicTacToeIntent()
}
