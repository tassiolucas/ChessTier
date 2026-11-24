package app.chesstier.academy.endgames

import app.chesstier.chess.Move
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.endgame.EndgameVerdict
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class Draw : EndgameOracle {
    override suspend fun probe(fen: String) = EndgameVerdict(EndgameOutcome.DRAW)
}

/** #609: the endgame game in progress must survive a configuration change. */
class EndgameSessionRestoreTest {
    private val fen = "4k3/8/8/8/8/8/K7/7r b - - 0 1"
    private fun session(goal: EndgameGoal = EndgameGoal.DRAW) = EndgameSession(fen, goal, EndgameJudge(Draw()))

    @Test fun restoresTheMovesAndTheSideToMove() = runTest {
        val a = session().also { it.play(Move("e8", "d8")); it.applyOpponent(Move("a2", "a3")) }
        val b = session().also { it.restore(a.saved) }
        assertEquals(a.game.fen(), b.game.fen())
        assertEquals(a.sans, b.sans)
        assertEquals(a.playerToMove, b.playerToMove)
    }

    @Test fun keepsTheHoldCountSoTheDrawGoalIsStillAchievedOnTime() = runTest {
        val a = session()
        repeat(EndgameSession.DRAW_HOLD_MOVES - 1) { i ->
            a.play(if (i % 2 == 0) Move("e8", "d8") else Move("d8", "e8"))
            a.applyOpponent(if (i % 2 == 0) Move("a2", "a3") else Move("a3", "a2"))
        }
        val b = session().also { it.restore(a.saved) }
        assertFalse(b.achieved)
        b.play(Move("d8", "e8"))
        assertTrue(b.achieved)
    }

    @Test fun anUnreadableSaveLeavesAFreshGame() {
        val b = session().also { it.restore("0 zz e8d8 nonsense") }
        assertEquals(session().game.fen(), b.game.fen())
    }
}
