package app.chesstier.academy.endgames

import app.chesstier.chess.Move
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.endgame.EndgameVerdict
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class AlwaysDraw : EndgameOracle {
    override suspend fun probe(fen: String) = EndgameVerdict(EndgameOutcome.DRAW)
}

class EndgameSessionTest {
    private fun session(fen: String, goal: EndgameGoal) = EndgameSession(fen, goal, EndgameJudge(AlwaysDraw()))

    @Test fun matingMoveWinsAWinLesson() = runTest {
        val s = session("7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", EndgameGoal.WIN)
        s.play(Move("f7", "g7"))
        assertEquals(EndgameStatus.WON, s.status)
        assertTrue(s.achieved)
    }

    @Test fun stalemateIsADrawThatAchievesADrawGoalButNotAWinGoal() = runTest {
        val fen = "7k/8/4Q1K1/8/8/8/8/8 w - - 0 1"
        val win = session(fen, EndgameGoal.WIN).also { it.play(Move("e6", "f7")) }
        assertEquals(EndgameStatus.DRAWN, win.status)
        assertFalse(win.achieved)
        val draw = session(fen, EndgameGoal.DRAW).also { it.play(Move("e6", "f7")) }
        assertTrue(draw.achieved)
    }

    @Test fun illegalMoveIsRejectedAndLeavesTheGameUntouched() = runTest {
        val s = session("7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", EndgameGoal.WIN)
        val before = s.game.fen()
        assertNull(s.play(Move("f7", "a1")))
        assertEquals(before, s.game.fen())
    }

    @Test fun aDrawGoalIsAchievedByHoldingLongEnough() = runTest {
        val s = session("4k3/8/8/8/8/8/K7/7r b - - 0 1", EndgameGoal.DRAW)
        repeat(EndgameSession.DRAW_HOLD_MOVES) { i ->
            assertFalse(s.achieved, "too early at move $i")
            s.play(if (i % 2 == 0) Move("e8", "d8") else Move("d8", "e8"))
            s.applyOpponent(if (i % 2 == 0) Move("a2", "a3") else Move("a3", "a2"))
        }
        assertTrue(s.achieved)
    }

    @Test fun resetGoesBackToTheStartPosition() = runTest {
        val s = session("7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", EndgameGoal.WIN)
        s.play(Move("f7", "g7"))
        s.reset()
        assertEquals(EndgameStatus.PLAYING, s.status)
        assertEquals("7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", s.game.fen())
    }
}

class EndgameSessionHistoryTest {
    private val fen = "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1"
    private fun session() = EndgameSession(fen, EndgameGoal.DRAW, EndgameJudge(AlwaysDraw()))

    @Test fun recordsPlayerAndOpponentMovesAsSan() = runTest {
        val s = session()
        s.play(Move("f7", "f8"))
        s.applyOpponent(Move("h8", "h7"))
        assertEquals(listOf("Qf8", "Kh7"), s.sans)
    }

    @Test fun placementAtPlyWalksBackFromTheLessonStartNotTheStandardStart() = runTest {
        val s = session()
        val start = s.game.placement
        s.play(Move("f7", "f8"))
        val afterOne = s.game.placement
        s.applyOpponent(Move("h8", "h7"))
        assertEquals(start, s.placementAt(0))
        assertEquals(afterOne, s.placementAt(1))
        assertEquals(s.game.placement, s.placementAt(2))
    }

    @Test fun rejectedMovesAreNotRecordedAndResetClearsTheHistory() = runTest {
        val s = session()
        s.play(Move("f7", "a1"))
        assertEquals(emptyList(), s.sans)
        s.play(Move("f7", "f8"))
        s.reset()
        assertEquals(emptyList(), s.sans)
    }
}
