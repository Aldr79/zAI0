package com.example.game.analytics

import com.example.game.domain.BotDifficulty
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.Player
import com.example.game.domain.RoundStatus

/** Кто сделал ход: человек или бот. */
enum class MoveActor { HUMAN, BOT }

/** Почему начался раунд. */
enum class RoundStartTrigger { INITIAL, NEW_GAME, DIFFICULTY_CHANGED, FIRST_MOVER_CHANGED, MODE_CHANGED }

/** Почему незавершённый раунд выброшен действием игрока. */
enum class AbandonReason { NEW_GAME, DIFFICULTY_CHANGED, FIRST_MOVER_CHANGED, MODE_CHANGED }

/** Итог раунда для человека (`NOT_APPLICABLE` — в `PVP`, там нет «человека против бота»). */
enum class HumanResult { WIN, LOSS, DRAW, NOT_APPLICABLE }

/** Статус раунда в момент сброса («Новая игра»). */
enum class RoundPhase { IN_PROGRESS, FINISHED }

/**
 * Продуктовое событие `FEAT-03`. Payload — только enum/`Int`/`Long`/`Boolean`:
 * ни одного `String`-поля, никакого свободного текста и PII (`AC-AL-21`).
 *
 * `name` — стабильное wire-имя схемы: меняется только вместе с версией схемы (`AC-AL-22`).
 * Envelope (`schema_version`, `session_id`, `event_seq`, `ts_ms`) в события не входит —
 * его добавляет декоратор на границе провайдера.
 */
sealed interface AnalyticsEvent {
    val name: String

    data class SessionStarted(
        val mode: GameMode,
        val difficulty: BotDifficulty,
        val firstMover: FirstMover,
        val isRestored: Boolean,
        val resumedMoves: Int
    ) : AnalyticsEvent {
        override val name: String get() = "session_started"
    }

    data class ModeSelected(
        val mode: GameMode,
        val previousMode: GameMode
    ) : AnalyticsEvent {
        override val name: String get() = "mode_selected"
    }

    data class DifficultySelected(
        val difficulty: BotDifficulty,
        val previousDifficulty: BotDifficulty
    ) : AnalyticsEvent {
        override val name: String get() = "difficulty_selected"
    }

    data class FirstMoverSelected(
        val firstMover: FirstMover,
        val previousFirstMover: FirstMover
    ) : AnalyticsEvent {
        override val name: String get() = "first_mover_selected"
    }

    data class RoundStarted(
        val roundIndex: Int,
        val mode: GameMode,
        val difficulty: BotDifficulty,
        val firstMover: FirstMover,
        val trigger: RoundStartTrigger
    ) : AnalyticsEvent {
        override val name: String get() = "round_started"
    }

    data class MoveMade(
        val actor: MoveActor,
        val symbol: Player,
        val cellIndex: Int,
        val moveNumber: Int,
        val mode: GameMode,
        val difficulty: BotDifficulty
    ) : AnalyticsEvent {
        override val name: String get() = "move_made"
    }

    data class RoundFinished(
        val roundIndex: Int,
        val outcome: RoundStatus,
        val winner: Player?,
        val humanResult: HumanResult,
        val moves: Int,
        val durationMs: Long?,
        val mode: GameMode,
        val difficulty: BotDifficulty,
        val firstMover: FirstMover
    ) : AnalyticsEvent {
        override val name: String get() = "round_finished"
    }

    data class RoundAbandoned(
        val roundIndex: Int,
        val reason: AbandonReason,
        val moves: Int,
        val durationMs: Long?,
        val mode: GameMode,
        val difficulty: BotDifficulty
    ) : AnalyticsEvent {
        override val name: String get() = "round_abandoned"
    }

    data class NewGameClicked(
        val roundIndex: Int,
        val roundPhase: RoundPhase,
        val moves: Int
    ) : AnalyticsEvent {
        override val name: String get() = "new_game_clicked"
    }
}
