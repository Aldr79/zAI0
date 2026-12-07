package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.domain.BotConfig
import com.example.game.domain.BotDifficulty
import com.example.game.domain.BotEngine
import com.example.game.domain.Cell
import com.example.game.domain.FirstMover
import com.example.game.domain.GameEngine
import com.example.game.domain.GameMode
import com.example.game.domain.GameState
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus
import com.example.game.domain.Score
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * MVI-ViewModel FEAT-01 + FEAT-02.
 *
 * @param botDispatcher диспетчер для отложенного хода бота; в тестах можно
 * подменить на `StandardTestDispatcher`, в проде — главный поток.
 */
class TicTacToeViewModel @JvmOverloads constructor(
    private val savedStateHandle: SavedStateHandle,
    private val botDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {

    private val _uiState = MutableStateFlow(TicTacToeUiState())
    val uiState: StateFlow<TicTacToeUiState> = _uiState.asStateFlow()

    private var botJob: Job? = null

    /** Монотонный токен поколения: отложенный ход применяется только при совпадении. */
    private var botTurnToken: Long = 0L

    /** Сид ГПСЧ бота, переживает поворот экрана и process death (пишется лениво в VS_BOT). */
    private var botSeed: Long? = null

    init {
        val config = readConfig()
        writeConfig(config)

        val restored: GameState = savedStateHandle[STATE_KEY] ?: GameState()
        savedStateHandle[STATE_KEY] = restored

        botSeed = savedStateHandle.get<Long>(SEED_KEY)

        _uiState.value = TicTacToeUiState.fromGameState(restored).withConfig(config)
        // EB-06: после восстановления при ходе бота он планируется заново.
        scheduleBotMoveIfNeeded()
    }

    fun onIntent(intent: TicTacToeIntent) {
        when (intent) {
            is TicTacToeIntent.CellClicked -> onCellClicked(intent.index)
            TicTacToeIntent.NewGameClicked -> onNewGameClicked()
            is TicTacToeIntent.ModeSelected -> onModeSelected(intent.mode)
            is TicTacToeIntent.DifficultySelected -> onDifficultySelected(intent.difficulty)
            is TicTacToeIntent.FirstMoverSelected -> onFirstMoverSelected(intent.firstMover)
        }
    }

    // --- Интенты ---------------------------------------------------------

    private fun onCellClicked(index: Int) {
        val current = _uiState.value
        val config = current.config

        if (config.mode == GameMode.VS_BOT) {
            // В VS_BOT человек ходит только в свой ход и не может ходить за бота.
            if (current.status != RoundStatus.IN_PROGRESS) return
            if (current.isBotThinking) return
            if (current.currentPlayer != config.humanSymbol) return
        }

        val before = current.toGameState()
        val after = GameEngine.makeMove(before, index)
        if (after == before) return
        applyState(after, config)
    }

    private fun onNewGameClicked() {
        val current = _uiState.value
        cancelBotMove()
        applyState(GameEngine.newRound(current.toGameState()), current.config)
    }

    private fun onModeSelected(mode: GameMode) {
        val current = _uiState.value
        if (current.config.mode == mode) return // EB-08
        cancelBotMove()
        // Новый матч: поле и счёт сбрасываются.
        applyState(GameState(), current.config.copy(mode = mode))
    }

    private fun onDifficultySelected(difficulty: BotDifficulty) {
        val current = _uiState.value
        if (current.config.difficulty == difficulty) return // EB-08
        cancelBotMove()
        // Новый раунд: поле чистое, счёт сохраняется.
        applyState(GameEngine.newRound(current.toGameState()), current.config.copy(difficulty = difficulty))
    }

    private fun onFirstMoverSelected(firstMover: FirstMover) {
        val current = _uiState.value
        if (current.config.firstMover == firstMover) return // EB-08
        cancelBotMove()
        applyState(GameEngine.newRound(current.toGameState()), current.config.copy(firstMover = firstMover))
    }

    // --- Единая точка записи состояния ----------------------------------

    private fun applyState(gameState: GameState, config: BotConfig) {
        savedStateHandle[STATE_KEY] = gameState
        writeConfig(config)
        _uiState.value = TicTacToeUiState.fromGameState(gameState).withConfig(config)
        scheduleBotMoveIfNeeded()
    }

    // --- Ход бота ---------------------------------------------------------

    private fun scheduleBotMoveIfNeeded() {
        val snapshot = _uiState.value
        val config = snapshot.config

        if (config.mode != GameMode.VS_BOT) return
        if (snapshot.status != RoundStatus.IN_PROGRESS) return
        if (snapshot.currentPlayer != config.botSymbol) return
        if (botJob?.isActive == true) return

        val token = ++botTurnToken
        _uiState.value = snapshot.copy(isBotThinking = true)

        botJob = viewModelScope.launch(botDispatcher) {
            delay(BotEngine.BOT_THINK_DELAY_MS)

            // Защита от «протухшего» хода после новой игры/смены конфигурации.
            val current = _uiState.value
            if (token != botTurnToken) return@launch
            if (current.config != config) return@launch
            if (current.status != RoundStatus.IN_PROGRESS ||
                current.currentPlayer != config.botSymbol
            ) {
                _uiState.value = current.copy(isBotThinking = false)
                return@launch
            }

            val gameState = current.toGameState()
            val seed = botSeed ?: Random.nextLong().also {
                botSeed = it
                savedStateHandle[SEED_KEY] = it
            }
            val random = Random(BotEngine.mixSeed(seed, gameState.moveCount))
            val move = BotEngine.chooseMove(gameState, config.difficulty, random)
            if (move == null) {
                _uiState.value = current.copy(isBotThinking = false)
                return@launch
            }

            val next = GameEngine.makeMove(gameState, move)
            savedStateHandle[STATE_KEY] = next
            _uiState.value = TicTacToeUiState.fromGameState(next).withConfig(config)
            scheduleBotMoveIfNeeded()
        }
    }

    private fun cancelBotMove() {
        botTurnToken++
        botJob?.cancel()
        botJob = null
        val current = _uiState.value
        if (current.isBotThinking) {
            _uiState.value = current.copy(isBotThinking = false)
        }
    }

    // --- Сохранение конфигурации -----------------------------------------

    private fun readConfig(): BotConfig = BotConfig(
        mode = readEnum(MODE_KEY, GameMode.PVP),
        difficulty = readEnum(DIFFICULTY_KEY, BotDifficulty.MEDIUM),
        firstMover = readEnum(FIRST_MOVER_KEY, FirstMover.HUMAN)
    )

    private fun writeConfig(config: BotConfig) {
        // Ключи, совпадающие с дефолтом, не пишем (и убираем старые), чтобы
        // в PvP-режиме SavedStateHandle оставался совместим с FEAT-01:
        // только tictactoe_game_state.
        writeEnum(MODE_KEY, config.mode, GameMode.PVP)
        writeEnum(DIFFICULTY_KEY, config.difficulty, BotDifficulty.MEDIUM)
        writeEnum(FIRST_MOVER_KEY, config.firstMover, FirstMover.HUMAN)
    }

    private fun <T : Enum<T>> writeEnum(key: String, value: T, default: T) {
        if (value == default) {
            savedStateHandle.remove<String>(key)
        } else {
            savedStateHandle[key] = value.name
        }
    }

    private inline fun <reified T : Enum<T>> readEnum(key: String, default: T): T {
        val name = savedStateHandle.get<String>(key) ?: return default
        return enumValues<T>().firstOrNull { it.name == name } ?: default
    }

    companion object {
        const val STATE_KEY = "tictactoe_game_state"
        const val MODE_KEY = "game_mode"
        const val DIFFICULTY_KEY = "bot_difficulty"
        const val FIRST_MOVER_KEY = "first_mover"
        const val SEED_KEY = "bot_random_seed"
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
    val moveCount: Int = 0,
    val config: BotConfig = BotConfig(),
    val isBotThinking: Boolean = false,
    val humanSymbol: Player? = null,
    val botSymbol: Player? = null
) {
    val turnText: String
        get() = when {
            isBotThinking -> "Бот думает…"
            status == RoundStatus.IN_PROGRESS ->
                "Ход: ${if (currentPlayer == Player.X) "X" else "O"}"
            status == RoundStatus.X_WON -> "Победил X!"
            status == RoundStatus.O_WON -> "Победил O!"
            else -> "Ничья!"
        }

    /** Подпись «Вы — X» / «Вы — O» только в режиме против бота. */
    val humanSymbolLabel: String?
        get() = humanSymbol?.let { "Вы — ${if (it == Player.X) "X" else "O"}" }

    fun toGameState(): GameState =
        GameState(board, currentPlayer, status, winningLine, score, moveCount)

    /** Применяет конфигурацию режима (символы человека/бота — только в VS_BOT). */
    fun withConfig(config: BotConfig): TicTacToeUiState {
        val vsBot = config.mode == GameMode.VS_BOT
        return copy(
            config = config,
            humanSymbol = if (vsBot) config.humanSymbol else null,
            botSymbol = if (vsBot) config.botSymbol else null
        )
    }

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
    data class ModeSelected(val mode: GameMode) : TicTacToeIntent()
    data class DifficultySelected(val difficulty: BotDifficulty) : TicTacToeIntent()
    data class FirstMoverSelected(val firstMover: FirstMover) : TicTacToeIntent()
}
