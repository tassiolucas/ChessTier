package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engine.FallbackHumanEngine
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.OpponentPace
import app.chesstier.game.OpponentPacePreference
import app.chesstier.game.OpponentPause
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OpponentPauseTest {
    private class Time(var now: Long = 0) : TimeSource {
        override fun nowMs() = now
    }

    private suspend fun kotlinx.coroutines.test.TestScope.loopWith(
        pauseMs: Long,
        time: Time,
        events: MutableList<String>,
    ): Pair<MockChessnutBoard, GameLoop> {
        val board = MockChessnutBoard()
        board.connect()
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val loop = GameLoop(
            board, engine, PlayerColor.WHITE,
            timeControl = TimeControl(600_000), timeSource = time,
            replyPauseMs = { pauseMs },
        )
        loop.onEvent { events += it.kind }
        loop.start()
        return board to loop
    }

    @Test
    fun opponentMoveShowsOnlyAfterTheConfiguredPause() = runTest {
        val events = mutableListOf<String>()
        val (board, _) = loopWith(700, Time(), events)
        launch { board.applyUciMove("e2e4") }
        advanceTimeBy(699)
        runCurrent()
        assertTrue("user_move" in events)
        assertFalse("engine_move" in events, "opponent moved before the pause ended")
        advanceTimeBy(2)
        runCurrent()
        assertTrue("engine_move" in events)
    }

    @Test
    fun visualPauseIsNotChargedToAnyClock() = runTest {
        val time = Time()
        val events = mutableListOf<String>()
        val (board, loop) = loopWith(700, time, events)
        launch { board.applyUciMove("e2e4") }
        runCurrent()
        val whiteBefore = loop.remainingMs(PlayerColor.WHITE)
        val blackBefore = loop.remainingMs(PlayerColor.BLACK)
        time.now += 700
        advanceTimeBy(701)
        runCurrent()
        assertTrue("engine_move" in events)
        assertEquals(whiteBefore, loop.remainingMs(PlayerColor.WHITE))
        assertEquals(blackBefore, loop.remainingMs(PlayerColor.BLACK))
    }

    @Test
    fun paceChoiceSurvivesRestart() {
        val store = InMemoryKeyValueStore()
        assertEquals(OpponentPace.NORMAL, OpponentPacePreference(store).selected)
        OpponentPacePreference(store).select(OpponentPace.SLOW)
        assertEquals(OpponentPace.SLOW, OpponentPacePreference(store).selected)
    }

    @Test
    fun normalPaceStaysBetween600And1000Ms() {
        assertEquals(600L, OpponentPause.gameTargetMs(OpponentPace.NORMAL, 0.0))
        assertEquals(1000L, OpponentPause.gameTargetMs(OpponentPace.NORMAL, 1.0))
        assertEquals(500L, OpponentPause.puzzleTargetMs(OpponentPace.NORMAL))
    }

    @Test
    fun paceOrdersFastBelowNormalBelowSlow() {
        val f = OpponentPause.gameTargetMs(OpponentPace.FAST, 0.5)
        val n = OpponentPause.gameTargetMs(OpponentPace.NORMAL, 0.5)
        val s = OpponentPause.gameTargetMs(OpponentPace.SLOW, 0.5)
        assertTrue(f in 1 until n && n < s)
    }

    @Test
    fun pauseShrinksByTheTimeTheEngineAlreadyTook() {
        assertEquals(0L, OpponentPause.remainingPauseMs(target = 700, engineMs = 900))
        assertEquals(200L, OpponentPause.remainingPauseMs(target = 700, engineMs = 500))
    }
}

class OpponentSlideSpeedTest {
    @Test
    fun slideFollowsThePaceChoice() {
        val fast = OpponentPause.slideMs(OpponentPace.FAST)
        val normal = OpponentPause.slideMs(OpponentPace.NORMAL)
        val slow = OpponentPause.slideMs(OpponentPace.SLOW)
        assertTrue(fast < normal && normal < slow, "fast=$fast normal=$normal slow=$slow")
    }

    @Test
    fun normalSlideKeepsTheOriginalLength() {
        assertEquals(260, OpponentPause.slideMs(OpponentPace.NORMAL))
    }
}
