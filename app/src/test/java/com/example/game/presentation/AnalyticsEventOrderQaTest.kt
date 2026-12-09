package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.game.analytics.AnalyticsEvent
import com.example.game.analytics.GameAnalytics
import com.example.game.analytics.MoveActor
import com.example.game.domain.BotDifficulty
import com.example.game.domain.Cell
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.GameState
import com.example.game.domain.RoundStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Дополнительная JVM-проверка к `AC-AL` (`docs/ANALYTICS.md` §6.5–6.6, §7).
 *
 * Закрывает то, что существующие AC-тесты фиксируют количеством, но не порядком:
 * `move_made` обязан попасть в лог до `round_finished`, а `session_started` —
 * первым событием сессии. Порядок важен для воронки: если финал окажется раньше
 * хода, аналитика потеряет последний ход раунда.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsEventOrderQaTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class RecordingAnalytics : GameAnalytics {
        val events = mutableListOf<AnalyticsEvent>()

        override fun track(event: AnalyticsEvent) {
            events += event
        }
    }

    private fun viewModel(
        handle: SavedStateHandle = SavedStateHandle(),
        analytics: GameAnalytics
    ): TicTacToeViewModel = TicTacToeViewModel(handle, dispatcher, analytics) { 0L }

    @Test
    fun `session started is the first event and round started follows it`() {
        val recording = RecordingAnalytics()
        viewModel(analytics = recording)

        assertTrue(recording.events.first() is AnalyticsEvent.SessionStarted)
        assertTrue(recording.events[1] is AnalyticsEvent.RoundStarted)
        assertEquals(1, recording.events.count { it is AnalyticsEvent.SessionStarted })
    }

    @Test
    fun `human winning move is logged immediately before round finished`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)

        for (cell in listOf(0, 3, 1, 4, 2)) {
            vm.onIntent(TicTacToeIntent.CellClicked(cell))
        }

        val winningMoveIndex = recording.events.indexOfLast {
            it is AnalyticsEvent.MoveMade && it.moveNumber == 5
        }
        val finishedIndex = recording.events.indexOfLast { it is AnalyticsEvent.RoundFinished }

        assertTrue(winningMoveIndex >= 0, "пятый ход должен попасть в лог")
        assertTrue(
            winningMoveIndex < finishedIndex,
            "move_made (index=$winningMoveIndex) обязан идти до round_finished (index=$finishedIndex)"
        )
        assertEquals(
            winningMoveIndex + 1,
            finishedIndex,
            "между последним ходом и финалом не должно быть других событий"
        )
        assertEquals(1, recording.events.count { it is AnalyticsEvent.RoundFinished })
    }

    @Test
    fun `bot winning move is logged immediately before round finished`() = runTest(dispatcher) {
        // Бот играет O, у него уже 3 и 4; восстановленный раунд, бот добивает 5.
        val state = GameState(
            board = List(9) { index ->
                when (index) {
                    0, 1, 8 -> Cell.X
                    3, 4 -> Cell.O
                    else -> Cell.EMPTY
                }
            },
            currentPlayer = com.example.game.domain.Player.O,
            status = RoundStatus.IN_PROGRESS,
            moveCount = 5
        )
        val handle = SavedStateHandle(
            mapOf(
                TicTacToeViewModel.STATE_KEY to state,
                TicTacToeViewModel.MODE_KEY to GameMode.VS_BOT.name,
                TicTacToeViewModel.FIRST_MOVER_KEY to FirstMover.HUMAN.name,
                TicTacToeViewModel.DIFFICULTY_KEY to BotDifficulty.HARD.name,
                TicTacToeViewModel.SEED_KEY to 11L
            )
        )
        val recording = RecordingAnalytics()
        viewModel(handle = handle, analytics = recording)

        advanceUntilIdle()

        val finished = recording.events.single { it is AnalyticsEvent.RoundFinished }
        assertEquals(RoundStatus.O_WON, (finished as AnalyticsEvent.RoundFinished).outcome)

        val finishedIndex = recording.events.indexOf(finished)
        val botMoveIndex = recording.events.indexOfLast {
            it is AnalyticsEvent.MoveMade && it.actor == MoveActor.BOT
        }
        assertTrue(botMoveIndex >= 0, "ход бота должен попасть в лог")
        assertTrue(
            botMoveIndex < finishedIndex,
            "ход бота (index=$botMoveIndex) обязан идти до round_finished (index=$finishedIndex)"
        )
        assertEquals(1, recording.events.count { it is AnalyticsEvent.MoveMade })
        assertEquals(
            recording.events.lastIndex,
            finishedIndex,
            "round_finished — последнее событие раунда"
        )
    }
}
