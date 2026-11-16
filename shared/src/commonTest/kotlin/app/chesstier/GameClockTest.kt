package app.chesstier

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.ClockPolicy
import app.chesstier.game.GameClock
import app.chesstier.game.GameEvent
import app.chesstier.game.GameLoop
import app.chesstier.game.GamePhase
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeTime(var now: Long = 0) : TimeSource {
    override fun nowMs() = now
}

private class QuietEngine(private vararg val replies: String) : ChessEngine {
    private var next = 0
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(replies[next++])!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class GameClockTest {
    private val time = FakeTime()
    private val white = PlayerColor.WHITE
    private val black = PlayerColor.BLACK

    private fun clock(control: TimeControl = TimeControl.DEFAULT) = GameClock(control, time)

    @Test
    fun defaultIsTenMinutesNoIncrement() {
        assertEquals(TimeControl(600_000, 0), TimeControl.DEFAULT)
        assertEquals(600_000, clock().remainingMs(white))
    }

    @Test
    fun onlyTheSideToMoveRuns() {
        val c = clock().also { it.start(white) }
        time.now += 4_000
        assertEquals(596_000, c.remainingMs(white))
        assertEquals(600_000, c.remainingMs(black))
    }

    @Test
    fun switchPassesTheTurnAndAddsIncrement() {
        val c = clock(TimeControl(60_000, 2_000)).also { it.start(white) }
        time.now += 5_000
        c.switch()
        assertEquals(57_000, c.remainingMs(white))
        assertEquals(black, c.runningSide)
        time.now += 1_000
        assertEquals(59_000, c.remainingMs(black))
        assertEquals(57_000, c.remainingMs(white))
    }

    @Test
    fun pauseFreezesAndResumeContinues() {
        val c = clock().also { it.start(white) }
        time.now += 1_000
        c.pause()
        time.now += 60_000
        assertEquals(599_000, c.remainingMs(white))
        assertNull(c.runningSide)
        c.resume(white)
        time.now += 1_000
        assertEquals(598_000, c.remainingMs(white))
    }

    @Test
    fun pauseAndSwitchWhileStoppedAreNoOps() {
        val c = clock()
        c.pause()
        c.switch()
        assertNull(c.runningSide)
        assertEquals(600_000, c.remainingMs(black))
    }

    @Test
    fun flagFallsWhenTimeRunsOutAndIsNeverNegative() {
        val c = clock(TimeControl(10_000)).also { it.start(black) }
        assertNull(c.flagged())
        time.now += 10_001
        assertEquals(black, c.flagged())
        assertEquals(0, c.remainingMs(black))
    }

    @Test
    fun flaggedMoverGetsNoIncrement() {
        val c = clock(TimeControl(1_000, 5_000)).also { it.start(white) }
        time.now += 2_000
        c.switch()
        assertEquals(0, c.remainingMs(white))
    }

    @Test
    fun untimedClockCountsUpAndNeverFlags() {
        val c = GameClock(null, time).also { it.start(white) }
        time.now += 4_000
        assertEquals(4_000, c.remainingMs(white))
        assertEquals(0, c.remainingMs(black))
        time.now += 100_000_000
        assertNull(c.flagged())
        c.switch()
        time.now += 1_000
        assertEquals(100_004_000, c.remainingMs(white))
        assertEquals(1_000, c.remainingMs(black))
    }

    @Test
    fun floorsOneToThreeAreUntimedAndHigherFloorsAreTimed() {
        assertNull(ClockPolicy.timeControlFor(1))
        assertNull(ClockPolicy.timeControlFor(3))
        assertEquals(TimeControl.DEFAULT, ClockPolicy.timeControlFor(4))
        assertEquals(TimeControl.DEFAULT, ClockPolicy.timeControlFor(12))
        assertEquals(TimeControl.DEFAULT, ClockPolicy.timeControlFor(null))
    }

    @Test
    fun invalidTimeControlIsRejected() {
        assertFailsWith<IllegalArgumentException> { TimeControl(0) }
        assertFailsWith<IllegalArgumentException> { TimeControl(1_000, -1) }
    }

    @Test
    fun matingMaterialRules() {
        fun mates(fen: String, whiteSide: Boolean) = ChessGame.fromFen(fen)!!.hasMatingMaterial(whiteSide)
        assertFalse(mates("8/8/8/4k3/8/8/8/4K3 w - - 0 1", true))
        assertFalse(mates("8/8/8/4k3/8/8/8/3NK3 w - - 0 1", true))
        assertTrue(mates("8/8/8/4k3/8/8/8/2BNK3 w - - 0 1", true))
        assertTrue(mates("8/8/8/4k3/8/8/4P3/4K3 w - - 0 1", true))
        assertTrue(mates("8/8/8/4k3/8/8/8/3QK3 w - - 0 1", true))
        assertFalse(mates("8/8/8/4k3/8/8/4P3/4K3 w - - 0 1", false))
    }
}

class GameLoopClockTest {
    private val time = FakeTime()
    private val settle = 300L

    private fun TestScope.newLoop(
        board: SimulatedChessnutBoard,
        engine: ChessEngine,
        control: TimeControl? = TimeControl.DEFAULT,
    ) = GameLoop(
        board, engine, PlayerColor.WHITE,
        settleMs = settle, ambiguityGraceMs = 2_000,
        scope = CoroutineScope(backgroundScope.coroutineContext + Job()),
        timeControl = control,
        timeSource = time,
    )

    private suspend fun TestScope.play(board: SimulatedChessnutBoard, vararg changes: Pair<String, String>) {
        board.edit(*changes)
        advanceTimeBy(settle + 1)
        runCurrent()
    }

    @Test
    fun chessnutMoveSwitchesTheClock() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine("e7e5"))
        loop.start()
        time.now += 5_000
        play(board, "e2" to "", "e4" to "P")
        assertEquals(595_000, loop.remainingMs(PlayerColor.WHITE))
        time.now += 3_000
        assertEquals(597_000, loop.remainingMs(PlayerColor.BLACK))
        assertEquals(595_000, loop.remainingMs(PlayerColor.WHITE))
        // A pessoa executa o lance do oponente: o relógio volta para as brancas.
        play(board, "e7" to "", "e5" to "p")
        time.now += 2_000
        assertEquals(593_000, loop.remainingMs(PlayerColor.WHITE))
        assertEquals(597_000, loop.remainingMs(PlayerColor.BLACK))
    }

    @Test
    fun pausedClockDoesNotRunUntilResumed() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine())
        loop.start()
        time.now += 1_000
        loop.pauseClock()
        loop.pauseClock()
        time.now += 100_000
        assertEquals(599_000, loop.remainingMs(PlayerColor.WHITE))
        loop.resumeClock()
        time.now += 1_000
        assertEquals(598_000, loop.remainingMs(PlayerColor.WHITE))
    }

    @Test
    fun flagEndsTheGameOnTime() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine(), TimeControl(10_000))
        val events = mutableListOf<GameEvent>().also { list -> loop.onEvent { list += it } }
        loop.start()
        time.now += 9_000
        assertFalse(loop.checkFlag())
        time.now += 2_000
        assertTrue(loop.checkFlag())
        assertEquals("0-1", loop.result)
        assertEquals(GamePhase.GAME_OVER, loop.phase)
        assertTrue(loop.resultReason!!.startsWith(GameLoop.TIME_REASON))
        assertEquals("0-1", events.last { it.kind == "game_over" }.detail["result"])
        assertFalse(loop.checkFlag(), "idempotent once the game is over")
        assertFalse(loop.takeBack(), "a game lost on time cannot be undone")
    }

    @Test
    fun untimedGameShowsRisingTimeAndNeverLosesOnTime() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine(), null)
        loop.start()
        time.now += 3_600_000
        assertFalse(loop.checkFlag())
        assertEquals(3_600_000, loop.remainingMs(PlayerColor.WHITE))
        assertNull(loop.result)
        play(board, "e2" to "", "e4" to "P")
        assertEquals(1, loop.snapshot().movesUci.size)
    }

    @Test
    fun moveAfterFlagIsRejected() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine(), TimeControl(10_000))
        loop.start()
        time.now += 11_000
        play(board, "e2" to "", "e4" to "P")
        assertEquals("0-1", loop.result)
        assertTrue(loop.snapshot().movesUci.isEmpty())
    }

    @Test
    fun resumedGameKeepsTheSavedTimes() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine())
        board.send(app.chesstier.chess.ChessGame().also {
            it.applyMove(Move("e2", "e4")); it.applyMove(Move("e7", "e5"))
        }.placement)
        assertTrue(loop.resume(listOf("e2e4", "e7e5"), BoardOrientation.Normal, whiteMs = 123_000, blackMs = 456_000))
        assertEquals(123_000, loop.remainingMs(PlayerColor.WHITE))
        assertEquals(456_000, loop.remainingMs(PlayerColor.BLACK))
        val snap = loop.snapshot()
        assertEquals(123_000, snap.whiteMs)
        assertEquals(456_000, snap.blackMs)
    }

    @Test
    fun resumeWithoutSavedTimesStartsFromTheTimeControl() = runTest {
        val board = SimulatedChessnutBoard()
        val loop = newLoop(board, QuietEngine())
        assertTrue(loop.resume(listOf("e2e4"), BoardOrientation.Normal))
        assertEquals(600_000, loop.remainingMs(PlayerColor.WHITE))
    }
}

class SessionClockPersistenceTest {
    @Test
    fun opponentIdRoundTripsAndOldJsonHasNone() {
        val store = InMemoryKeyValueStore()
        val repo = SessionRepository(store)
        repo.save(ActiveGameSession(movesUci = listOf("e2e4"), opponentId = "x"))
        assertEquals("x", repo.load()!!.opponentId)
        store.putString(SessionRepository.KEY, """{"version":1,"movesUci":["e2e4"],"userColor":"WHITE"}""")
        assertNull(repo.load()!!.opponentId)
    }

    @Test
    fun oldSavedJsonWithoutClockLoads() {
        val store = InMemoryKeyValueStore()
        store.putString(SessionRepository.KEY, """{"version":1,"movesUci":["e2e4"],"userColor":"WHITE"}""")
        val loaded = SessionRepository(store).load()!!
        assertNull(loaded.clockWhiteMs)
        assertNull(loaded.clockBlackMs)
    }

    @Test
    fun clockRoundTripsAndNegativeValuesAreDropped() {
        val store = InMemoryKeyValueStore()
        val repo = SessionRepository(store)
        repo.save(ActiveGameSession(movesUci = listOf("e2e4"), clockWhiteMs = 5_000, clockBlackMs = -1))
        val loaded = repo.load()!!
        assertEquals(5_000L, loaded.clockWhiteMs)
        assertNull(loaded.clockBlackMs)
    }
}
