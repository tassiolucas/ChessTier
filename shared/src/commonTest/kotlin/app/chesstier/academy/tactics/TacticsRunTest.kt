package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleAttempt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TacticsRunTest {
    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private fun pos(id: String, rating: Int) = LessonPosition(id, fen, listOf("a1a8"), rating, setOf("backRankMate"))
    private val ra8 = Move.fromUci("a1a8")!!
    private val ra7 = Move.fromUci("a1a7")!!

    @Test fun cleanSolveRaisesTheRatingAndServesTheNext() {
        val run = TacticsRun(listOf(pos("a", 1500), pos("b", 1500)), Glicko2Rating())
        assertEquals("a", run.current?.puzzle?.id)
        assertEquals(PuzzleAttempt.Correct(null, true), run.attempt(ra8))
        run.advance()
        assertTrue(run.rating.rating > 1500.0)
        assertEquals("b", run.current?.puzzle?.id)
        assertEquals(listOf("a" to true), run.results)
    }

    @Test fun aMistakeMakesTheSolveCountAsALoss() {
        val run = TacticsRun(listOf(pos("a", 1500)), Glicko2Rating())
        assertEquals(PuzzleAttempt.Wrong, run.attempt(ra7))
        run.attempt(ra8)
        run.advance()
        assertTrue(run.rating.rating < 1500.0)
        assertEquals(listOf("a" to false), run.results)
        assertTrue(run.finished)
        assertNull(run.current)
    }

    @Test fun givingUpIsALossAndMovesOn() {
        val run = TacticsRun(listOf(pos("a", 1500), pos("b", 1500)), Glicko2Rating())
        run.giveUp()
        assertTrue(run.rating.rating < 1500.0)
        assertEquals("b", run.current?.puzzle?.id)
    }

    @Test fun advanceBeforeSolvingDoesNothingAndHintsCountAgainstClean() {
        val run = TacticsRun(listOf(pos("a", 1500)), Glicko2Rating())
        run.advance()
        assertEquals(1500.0, run.rating.rating)
        assertNotNull(run.hint())
        run.attempt(ra8)
        run.advance()
        assertEquals(listOf("a" to false), run.results)
    }

    @Test fun emptyOrUnplayablePositionsFinishAtOnce() {
        assertTrue(TacticsRun(emptyList(), Glicko2Rating()).finished)
        val broken = LessonPosition("x", "not a fen", listOf("a1a8"), 1500, emptySet())
        assertFalse(TacticsRun(listOf(broken, pos("a", 1500)), Glicko2Rating()).finished)
    }
}
