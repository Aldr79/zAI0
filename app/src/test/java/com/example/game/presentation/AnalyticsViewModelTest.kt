package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import com.example.game.analytics.AbandonReason
import com.example.game.analytics.AnalyticsEvent
import com.example.game.analytics.GameAnalytics
import com.example.game.analytics.HumanResult
import com.example.game.analytics.MoveActor
import com.example.game.analytics.NoOpGameAnalytics
import com.example.game.analytics.RoundPhase
import com.example.game.analytics.RoundStartTrigger
import com.example.game.domain.BotDifficulty
import com.example.game.domain.Cell
import com.example.game.domain.FirstMover
import com.example.game.domain.GameMode
import com.example.game.domain.GameState
import com.example.game.domain.Player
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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Приёмочные тесты `FEAT-03` по `docs/ANALYTICS.md` §7 — `AC-AL-01…19`, `AC-AL-23`.
 *
 * Каждый тест проверяет Observable Behaviour ViewModel, а не реализацию:
 * события собираются `RecordingAnalytics`, часы — лямбда с ручным временем,
 * ход бота продвигается `StandardTestDispatcher`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** `GameAnalytics`, который записывает события и считает вызовы `track`. */
    private class RecordingAnalytics : GameAnalytics {
        val events = mutableListOf<AnalyticsEvent>()
        var calls = 0

        override fun track(event: AnalyticsEvent) {
            calls += 1
            events += event
        }

        inline fun <reified T : AnalyticsEvent> eventsOf(): List<T> = events.filterIsInstance<T>()

        fun clear() {
            events.clear()
            calls = 0
        }
    }

    private fun viewModel(
        handle: SavedStateHandle = SavedStateHandle(),
        analytics: GameAnalytics = NoOpGameAnalytics,
        now: () -> Long = { 0L }
    ): TicTacToeViewModel = TicTacToeViewModel(handle, dispatcher, analytics, now)

    private fun TicTacToeViewModel.play(vararg cells: Int) {
        cells.forEach { onIntent(TicTacToeIntent.CellClicked(it)) }
    }

    private fun TicTacToeViewModel.newGame() = onIntent(TicTacToeIntent.NewGameClicked)

    private fun TicTacToeViewModel.selectMode(mode: GameMode) =
        onIntent(TicTacToeIntent.ModeSelected(mode))

    private fun TicTacToeViewModel.selectDifficulty(difficulty: BotDifficulty) =
        onIntent(TicTacToeIntent.DifficultySelected(difficulty))

    private fun TicTacToeViewModel.selectFirstMover(firstMover: FirstMover) =
        onIntent(TicTacToeIntent.FirstMoverSelected(firstMover))

    /** Победа X по верхней горизонтали: X — 0,1,2; O — 3,4. */
    private fun TicTacToeViewModel.playXWin() = play(0, 3, 1, 4, 2)

    // --- AC-AL-01: обратная совместимость ---------------------------------

    @Test
    fun `AC-AL-01 view model without analytics behaves exactly as with recording analytics`() {
        // Оба публичных конструктора без аналитики должны компилироваться и работать.
        val plain = TicTacToeViewModel(SavedStateHandle())
        val withDispatcher = TicTacToeViewModel(SavedStateHandle(), dispatcher)
        val recording = RecordingAnalytics()
        val observed = viewModel(analytics = recording)

        val listOfVms = listOf(plain, withDispatcher, observed)
        listOfVms.forEach { it.playXWin() }

        listOfVms.forEach {
            assertEquals(RoundStatus.X_WON, it.uiState.value.status)
            assertEquals(1, it.uiState.value.score.xWins)
        }
        assertEquals(plain.uiState.value, observed.uiState.value)
        assertEquals(plain.uiState.value, withDispatcher.uiState.value)

        listOfVms.forEach { it.newGame() }
        assertEquals(plain.uiState.value, observed.uiState.value)
        assertEquals(RoundStatus.IN_PROGRESS, observed.uiState.value.status)
        assertEquals(1, observed.uiState.value.score.xWins)
    }

    // --- AC-AL-02 / AC-AL-03: сессия ровно один раз ------------------------

    @Test
    fun `AC-AL-02 cold start emits exactly one session started`() {
        val recording = RecordingAnalytics()
        viewModel(analytics = recording)

        val sessions = recording.eventsOf<AnalyticsEvent.SessionStarted>()
        assertEquals(1, sessions.size)
        assertEquals(GameMode.PVP, sessions[0].mode)
        assertEquals(BotDifficulty.MEDIUM, sessions[0].difficulty)
        assertEquals(FirstMover.HUMAN, sessions[0].firstMover)
        assertFalse(sessions[0].isRestored)
        assertEquals(0, sessions[0].resumedMoves)
    }

    @Test
    fun `AC-AL-03 intents do not duplicate session started`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)

        vm.play(0)
        vm.newGame()
        vm.selectMode(GameMode.VS_BOT)
        vm.selectDifficulty(BotDifficulty.HARD)

        assertEquals(1, recording.eventsOf<AnalyticsEvent.SessionStarted>().size)
    }

    // --- AC-AL-04 / AC-AL-05: восстановление и старт раунда ----------------

    @Test
    fun `AC-AL-04 restored session reports isRestored and does not repeat round started`() {
        val state = GameState(
            board = List(9) { index -> if (index == 4) Cell.X else Cell.EMPTY },
            currentPlayer = Player.O,
            status = RoundStatus.IN_PROGRESS,
            moveCount = 1
        )
        val handle = SavedStateHandle(mapOf(TicTacToeViewModel.STATE_KEY to state))
        val recording = RecordingAnalytics()

        val vm = viewModel(handle = handle, analytics = recording)

        val sessions = recording.eventsOf<AnalyticsEvent.SessionStarted>()
        assertEquals(1, sessions.size)
        assertTrue(sessions[0].isRestored)
        assertEquals(1, sessions[0].resumedMoves)
        assertTrue(recording.eventsOf<AnalyticsEvent.RoundStarted>().isEmpty())
        // Восстановленное состояние игры не изменилось.
        assertEquals(Cell.X, vm.uiState.value.board[4])
        assertEquals(1, vm.uiState.value.moveCount)
    }

    @Test
    fun `AC-AL-05 cold start ends with initial round started`() {
        val recording = RecordingAnalytics()
        viewModel(analytics = recording)

        val last = recording.events.last()
        assertTrue(last is AnalyticsEvent.RoundStarted)
        last as AnalyticsEvent.RoundStarted
        assertEquals(1, last.roundIndex)
        assertEquals(RoundStartTrigger.INITIAL, last.trigger)
    }

    // --- AC-AL-06 / AC-AL-07: настройки только при изменении --------------

    @Test
    fun `AC-AL-06 mode selected only on a real change`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)

        vm.selectMode(GameMode.PVP)
        assertTrue(recording.eventsOf<AnalyticsEvent.ModeSelected>().isEmpty())

        vm.selectMode(GameMode.VS_BOT)
        val events = recording.eventsOf<AnalyticsEvent.ModeSelected>()
        assertEquals(1, events.size)
        assertEquals(GameMode.VS_BOT, events[0].mode)
        assertEquals(GameMode.PVP, events[0].previousMode)
    }

    @Test
    fun `AC-AL-07 difficulty and first mover are tracked only on a real change`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.selectMode(GameMode.VS_BOT)
        recording.clear()

        vm.selectDifficulty(BotDifficulty.MEDIUM)
        vm.selectFirstMover(FirstMover.HUMAN)
        assertTrue(recording.eventsOf<AnalyticsEvent.DifficultySelected>().isEmpty())
        assertTrue(recording.eventsOf<AnalyticsEvent.FirstMoverSelected>().isEmpty())

        vm.selectDifficulty(BotDifficulty.HARD)
        vm.selectFirstMover(FirstMover.BOT)

        val difficulties = recording.eventsOf<AnalyticsEvent.DifficultySelected>()
        assertEquals(1, difficulties.size)
        assertEquals(BotDifficulty.HARD, difficulties[0].difficulty)
        assertEquals(BotDifficulty.MEDIUM, difficulties[0].previousDifficulty)

        val firstMovers = recording.eventsOf<AnalyticsEvent.FirstMoverSelected>()
        assertEquals(1, firstMovers.size)
        assertEquals(FirstMover.BOT, firstMovers[0].firstMover)
        assertEquals(FirstMover.HUMAN, firstMovers[0].previousFirstMover)
    }

    // --- AC-AL-08 / AC-AL-09: ходы человека --------------------------------

    @Test
    fun `AC-AL-08 human move is tracked once with its payload`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        recording.clear()

        vm.play(0)

        val moves = recording.eventsOf<AnalyticsEvent.MoveMade>()
        assertEquals(1, moves.size)
        assertEquals(MoveActor.HUMAN, moves[0].actor)
        assertEquals(Player.X, moves[0].symbol)
        assertEquals(0, moves[0].cellIndex)
        assertEquals(1, moves[0].moveNumber)
        assertEquals(GameMode.PVP, moves[0].mode)
        assertTrue(recording.eventsOf<AnalyticsEvent.RoundFinished>().isEmpty())
    }

    @Test
    fun `AC-AL-09 rejected clicks are not tracked`() {
        val pvpRecording = RecordingAnalytics()
        val pvp = viewModel(analytics = pvpRecording)
        pvpRecording.clear()

        pvp.play(0)
        pvp.play(0)
        assertEquals(1, pvpRecording.eventsOf<AnalyticsEvent.MoveMade>().size)

        // VS_BOT, ход бота: клик человека до хода бота не порождает MoveMade(HUMAN).
        val botRecording = RecordingAnalytics()
        val botVm = viewModel(analytics = botRecording)
        botVm.selectMode(GameMode.VS_BOT)
        botVm.selectFirstMover(FirstMover.BOT)
        botRecording.clear()

        botVm.play(4)

        assertTrue(botRecording.eventsOf<AnalyticsEvent.MoveMade>().isEmpty())
    }

    @Test
    fun `AC-AL-10 bot and human moves are tracked separately`() = runTest(dispatcher) {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.selectMode(GameMode.VS_BOT)
        vm.selectFirstMover(FirstMover.BOT)
        recording.clear()

        advanceUntilIdle()

        val botMoves = recording.eventsOf<AnalyticsEvent.MoveMade>()
        assertEquals(1, botMoves.size)
        assertEquals(MoveActor.BOT, botMoves[0].actor)
        assertEquals(Player.X, botMoves[0].symbol)
        assertEquals(1, botMoves[0].moveNumber)

        val humanCell = vm.uiState.value.board.indexOfFirst { it == Cell.EMPTY }
        vm.play(humanCell)

        val allMoves = recording.eventsOf<AnalyticsEvent.MoveMade>()
        assertEquals(2, allMoves.size)
        assertEquals(MoveActor.HUMAN, allMoves[1].actor)
        assertEquals(Player.O, allMoves[1].symbol)
        assertEquals(2, allMoves[1].moveNumber)
    }

    // --- AC-AL-11 / AC-AL-12: завершение раунда ---------------------------

    @Test
    fun `AC-AL-11 win is tracked once with real duration`() {
        var now = 1_000L
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording, now = { now })
        recording.clear()

        vm.play(0, 3, 1, 4)
        now = 4_000L
        vm.play(2)

        val finished = recording.eventsOf<AnalyticsEvent.RoundFinished>()
        assertEquals(1, finished.size)
        assertEquals(RoundStatus.X_WON, finished[0].outcome)
        assertEquals(Player.X, finished[0].winner)
        assertEquals(HumanResult.NOT_APPLICABLE, finished[0].humanResult)
        assertEquals(5, finished[0].moves)
        assertEquals(3_000L, finished[0].durationMs)
        assertEquals(1, finished[0].roundIndex)
    }

    @Test
    fun `AC-AL-12 draw is tracked with null winner`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        recording.clear()

        vm.play(0, 1, 2, 3, 5, 4, 6, 8, 7)

        val finished = recording.eventsOf<AnalyticsEvent.RoundFinished>().single()
        assertEquals(RoundStatus.DRAW, finished.outcome)
        assertNull(finished.winner)
        assertEquals(HumanResult.DRAW, finished.humanResult)
        assertEquals(9, finished.moves)
    }

    @Test
    fun `AC-AL-13 finished round is not duplicated by later clicks`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.playXWin()
        val movesBefore = recording.eventsOf<AnalyticsEvent.MoveMade>().size

        vm.play(6, 6, 7)

        assertEquals(1, recording.eventsOf<AnalyticsEvent.RoundFinished>().size)
        assertEquals(movesBefore, recording.eventsOf<AnalyticsEvent.MoveMade>().size)
    }

    @Test
    fun `AC-AL-14 restored round does not invent a duration`() {
        val handle = SavedStateHandle()
        val first = TicTacToeViewModel(handle)
        first.play(0, 3)

        val recording = RecordingAnalytics()
        val restored = viewModel(handle = handle, analytics = recording, now = { 9_000L })
        restored.play(1, 4, 2)

        val session = recording.eventsOf<AnalyticsEvent.SessionStarted>().single()
        assertTrue(session.isRestored)
        assertEquals(2, session.resumedMoves)
        val finished = recording.eventsOf<AnalyticsEvent.RoundFinished>().single()
        assertEquals(RoundStatus.X_WON, finished.outcome)
        assertNull(finished.durationMs)
    }

    // --- AC-AL-15…18: abandonment и порядок событий -----------------------

    @Test
    fun `AC-AL-15 new game mid round abandons then starts`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.play(0, 3, 1)
        recording.clear()

        vm.newGame()

        assertEquals(3, recording.events.size)

        val abandoned = recording.events[0]
        assertTrue(abandoned is AnalyticsEvent.RoundAbandoned)
        abandoned as AnalyticsEvent.RoundAbandoned
        assertEquals(AbandonReason.NEW_GAME, abandoned.reason)
        assertEquals(3, abandoned.moves)
        assertEquals(1, abandoned.roundIndex)

        val clicked = recording.events[1]
        assertTrue(clicked is AnalyticsEvent.NewGameClicked)
        clicked as AnalyticsEvent.NewGameClicked
        assertEquals(RoundPhase.IN_PROGRESS, clicked.roundPhase)
        assertEquals(3, clicked.moves)
        assertEquals(1, clicked.roundIndex)

        val started = recording.events[2]
        assertTrue(started is AnalyticsEvent.RoundStarted)
        started as AnalyticsEvent.RoundStarted
        assertEquals(2, started.roundIndex)
        assertEquals(RoundStartTrigger.NEW_GAME, started.trigger)

        assertTrue(recording.eventsOf<AnalyticsEvent.RoundFinished>().isEmpty())
    }

    @Test
    fun `AC-AL-16 new game after a finished round is not abandonment`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.playXWin()
        recording.clear()

        vm.newGame()

        assertTrue(recording.eventsOf<AnalyticsEvent.RoundAbandoned>().isEmpty())
        val clicked = recording.eventsOf<AnalyticsEvent.NewGameClicked>().single()
        assertEquals(RoundPhase.FINISHED, clicked.roundPhase)
        assertEquals(1, recording.eventsOf<AnalyticsEvent.RoundStarted>().size)
    }

    @Test
    fun `AC-AL-17 new game on an empty round is not abandonment`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        recording.clear()

        vm.newGame()

        assertTrue(recording.eventsOf<AnalyticsEvent.RoundAbandoned>().isEmpty())
        val clicked = recording.eventsOf<AnalyticsEvent.NewGameClicked>().single()
        assertEquals(RoundPhase.IN_PROGRESS, clicked.roundPhase)
        assertEquals(0, clicked.moves)
    }

    @Test
    fun `AC-AL-18 mode change abandons the round and starts a new one`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.play(0, 3)
        recording.clear()

        vm.selectMode(GameMode.VS_BOT)

        assertEquals(3, recording.events.size)
        val selected = recording.events[0] as AnalyticsEvent.ModeSelected
        assertEquals(GameMode.VS_BOT, selected.mode)

        val abandoned = recording.events[1] as AnalyticsEvent.RoundAbandoned
        assertEquals(AbandonReason.MODE_CHANGED, abandoned.reason)
        assertEquals(2, abandoned.moves)

        val started = recording.events[2] as AnalyticsEvent.RoundStarted
        assertEquals(RoundStartTrigger.MODE_CHANGED, started.trigger)
        assertEquals(GameMode.VS_BOT, started.mode)
    }

    // --- human_result в VS_BOT (карта §6.6) --------------------------------

    @Test
    fun `VS_BOT human result maps win and loss`() = runTest(dispatcher) {
        // WIN: человек X собрал 0,1 и закрывает 2 сразу после восстановления.
        val winState = GameState(
            board = List(9) { index ->
                when (index) {
                    0, 1 -> Cell.X
                    3, 4 -> Cell.O
                    else -> Cell.EMPTY
                }
            },
            currentPlayer = Player.X,
            status = RoundStatus.IN_PROGRESS,
            moveCount = 4
        )
        val winHandle = SavedStateHandle(
            mapOf(
                TicTacToeViewModel.STATE_KEY to winState,
                TicTacToeViewModel.MODE_KEY to GameMode.VS_BOT.name,
                TicTacToeViewModel.FIRST_MOVER_KEY to FirstMover.HUMAN.name,
                TicTacToeViewModel.DIFFICULTY_KEY to BotDifficulty.HARD.name
            )
        )
        val winRecording = RecordingAnalytics()
        val winVm = viewModel(handle = winHandle, analytics = winRecording)
        winVm.play(2)

        val win = winRecording.eventsOf<AnalyticsEvent.RoundFinished>().single()
        assertEquals(RoundStatus.X_WON, win.outcome)
        assertEquals(HumanResult.WIN, win.humanResult)

        // LOSS: бот O собрал 3,4 и добивает 5 своим ходом.
        val loseState = GameState(
            board = List(9) { index ->
                when (index) {
                    0, 1, 8 -> Cell.X
                    3, 4 -> Cell.O
                    else -> Cell.EMPTY
                }
            },
            currentPlayer = Player.O,
            status = RoundStatus.IN_PROGRESS,
            moveCount = 5
        )
        val loseHandle = SavedStateHandle(
            mapOf(
                TicTacToeViewModel.STATE_KEY to loseState,
                TicTacToeViewModel.MODE_KEY to GameMode.VS_BOT.name,
                TicTacToeViewModel.FIRST_MOVER_KEY to FirstMover.HUMAN.name,
                TicTacToeViewModel.DIFFICULTY_KEY to BotDifficulty.HARD.name,
                TicTacToeViewModel.SEED_KEY to 11L
            )
        )
        val loseRecording = RecordingAnalytics()
        val loseVm = viewModel(handle = loseHandle, analytics = loseRecording)
        advanceUntilIdle()

        val lose = loseRecording.eventsOf<AnalyticsEvent.RoundFinished>().single()
        assertEquals(RoundStatus.O_WON, lose.outcome)
        assertEquals(HumanResult.LOSS, lose.humanResult)
        assertEquals(1, loseRecording.eventsOf<AnalyticsEvent.MoveMade>().count { it.actor == MoveActor.BOT })
        assertNull(lose.durationMs)
        assertFalse(loseVm.uiState.value.isBotThinking)
    }

    // --- AC-AL-19 / AC-AL-23: exactly-once и no-op -------------------------
    @Test
    fun `AC-AL-19 repeated intent tracks exactly one move per state change`() {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)

        vm.play(3)
        vm.play(3)

        assertEquals(1, recording.eventsOf<AnalyticsEvent.MoveMade>().size)
        assertEquals(recording.events.size, recording.calls)
    }

    @Test
    fun `AC-AL-19 stale bot move after new game is not tracked`() = runTest(dispatcher) {
        val recording = RecordingAnalytics()
        val vm = viewModel(analytics = recording)
        vm.selectMode(GameMode.VS_BOT)
        vm.selectFirstMover(FirstMover.BOT)
        recording.clear()

        vm.newGame()
        advanceUntilIdle()

        val moves = recording.eventsOf<AnalyticsEvent.MoveMade>()
        assertEquals(1, moves.size)
        assertEquals(MoveActor.BOT, moves[0].actor)
        assertEquals(recording.events.size, recording.calls)
    }

    @Test
    fun `AC-AL-23 no-op analytics keeps state and bot timings identical`() = runTest(dispatcher) {
        // NoOpGameAnalytics — синглтон без состояния, track ничего не делает.
        assertSame(NoOpGameAnalytics, NoOpGameAnalytics)
        NoOpGameAnalytics.track(
            AnalyticsEvent.NewGameClicked(1, RoundPhase.IN_PROGRESS, 0)
        )

        val withoutAnalytics = TicTacToeViewModel(
            SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 7L)),
            dispatcher
        )
        val explicitNoOp = viewModel(
            handle = SavedStateHandle(mapOf(TicTacToeViewModel.SEED_KEY to 7L)),
            analytics = NoOpGameAnalytics
        )

        listOf(withoutAnalytics, explicitNoOp).forEach {
            it.selectMode(GameMode.VS_BOT)
            it.selectFirstMover(FirstMover.BOT)
        }
        advanceUntilIdle()

        assertEquals(withoutAnalytics.uiState.value, explicitNoOp.uiState.value)
        assertEquals(1, explicitNoOp.uiState.value.moveCount)
        assertFalse(explicitNoOp.uiState.value.isBotThinking)
    }
}
