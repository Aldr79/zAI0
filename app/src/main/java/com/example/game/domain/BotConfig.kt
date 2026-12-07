package com.example.game.domain

/** Режим игры: два игрока на одном экране или игра против бота. */
enum class GameMode { PVP, VS_BOT }

/** Уровень сложности бота. */
enum class BotDifficulty { EASY, MEDIUM, HARD }

/** Кто ходит первым в режиме против бота. */
enum class FirstMover { HUMAN, BOT }

/**
 * Конфигурация режима. Хранится в presentation-слое и `SavedStateHandle`,
 * но НЕ добавляется в доменный [GameState] (контракт FEAT-01 не меняется).
 */
data class BotConfig(
    val mode: GameMode = GameMode.PVP,
    val difficulty: BotDifficulty = BotDifficulty.MEDIUM,
    val firstMover: FirstMover = FirstMover.HUMAN
) {
    /** X всегда ходит первым, поэтому HUMAN → X, BOT → O. */
    val humanSymbol: Player get() = if (firstMover == FirstMover.HUMAN) Player.X else Player.O
    val botSymbol: Player get() = humanSymbol.opponent()
}
