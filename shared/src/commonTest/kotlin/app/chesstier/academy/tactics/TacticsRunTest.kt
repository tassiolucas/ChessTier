package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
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

    @Test fun showingTheSolutionKeepsThePuzzleOnTheBoardUntilNext() {
        val run = TacticsRun(listOf(pos("a", 1500), pos("b", 1500)), Glicko2Rating())
        assertEquals(listOf(ra8), run.showSolution())
        assertTrue(run.revealed)
        assertEquals("a", run.current?.puzzle?.id, "the puzzle stays: nothing jumps to the next one")
        assertEquals(1500.0, run.rating.rating, "no loss yet")
        assertEquals(PuzzleAttempt.Illegal, run.attempt(ra8), "the board is closed while the line is shown")
        run.advance()
        assertTrue(run.rating.rating < 1500.0)
        assertEquals(listOf("a" to false), run.results)
        assertEquals("b", run.current?.puzzle?.id)
        assertFalse(run.revealed)
    }

    @Test fun theFirstHintShowsThePieceAndTheSecondTheMove() {
        val run = TacticsRun(listOf(pos("a", 1500)), Glicko2Rating())
        assertNull(run.shownHint)
        assertEquals(PuzzleHint.FromSquare("a1"), run.hint())
        assertEquals(PuzzleHint.FromSquare("a1"), run.shownHint)
        assertEquals(PuzzleHint.FullMove(ra8), run.hint())
        assertEquals(PuzzleHint.FullMove(ra8), run.hint(), "no more rungs: the arrow stays")
        run.attempt(ra7)
        assertNull(run.shownHint, "a move clears the hint")
    }

    @Test fun aHintMakesTheSolveCountAsALoss() {
        val run = TacticsRun(listOf(pos("a", 1500)), Glicko2Rating())
        run.hint(); run.attempt(ra8); run.advance()
        assertEquals(listOf("a" to false), run.results)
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

    // #619: a configuration change rebuilds the run from its snapshot.
    private val pool = listOf(pos("a", 1500), pos("b", 1500), pos("c", 1500))
    private fun rebuilt(run: TacticsRun, onMiss: (String, String, Set<String>) -> Unit = { _, _, _ -> }) =
        assertNotNull(TacticsRun.restore(run.snapshot, pool, onMiss))

    @Test fun aRestoredRunLandsOnTheSamePuzzleWithTheSameRatingAndResults() {
        val run = TacticsRun(pool, Glicko2Rating(), startedAt = 1234L, cycleNumber = 3)
        run.attempt(ra8); run.advance(); run.attempt(ra7); run.attempt(ra8); run.advance()
        val back = rebuilt(run)
        assertEquals("c", back.current?.puzzle?.id)
        assertEquals(run.results, back.results)
        assertEquals(run.rating, back.rating)
        assertEquals(1234L, back.startedAt)
        assertEquals(3, back.cycleNumber)
        assertEquals(run.snapshot, back.snapshot)
    }

    @Test fun aRestoredRunKeepsTheHintAndTheShownSolution() {
        val hinted = TacticsRun(pool, Glicko2Rating()).also { it.hint() }
        assertEquals(PuzzleHint.FromSquare("a1"), rebuilt(hinted).shownHint)
        val shown = TacticsRun(pool, Glicko2Rating()).also { it.showSolution() }
        val back = rebuilt(shown)
        assertTrue(back.revealed)
        assertEquals(listOf(ra8), back.solutionLine)
        assertEquals("a", back.current?.puzzle?.id)
    }

    @Test fun aRestoredRunKeepsASolvedPuzzleWaitingForNext() {
        val run = TacticsRun(pool, Glicko2Rating()).also { it.attempt(ra8) }
        val back = rebuilt(run)
        assertTrue(back.current?.isSolved == true)
        assertEquals("a8", back.solvedSquare)
        assertTrue(back.results.isEmpty())
    }

    @Test fun replayingDoesNotReportTheSameMistakeAgain() {
        var misses = 0
        val run = TacticsRun(pool, Glicko2Rating()) { _, _, _ -> misses++ }
        run.attempt(ra7)
        assertEquals(1, misses)
        rebuilt(run) { _, _, _ -> misses++ }
        assertEquals(1, misses)
    }

    @Test fun anUnreadableOrStaleSnapshotGivesNoRun() {
        assertNull(TacticsRun.restore("", pool))
        assertNull(TacticsRun.restore("x|y", pool))
        assertNull(TacticsRun.restore("1500.0|350.0|0.06|0|0|a,gone|", pool), "a position left the pool")
    }

    @Test fun aWrongMoveSetsMissedUntilAHintOrTheNextPuzzle() {
        val run = TacticsRun(pool, Glicko2Rating())
        run.attempt(ra7)
        assertTrue(run.missed)
        assertTrue(rebuilt(run).missed, "it survives a recreation")
        run.hint()
        assertFalse(run.missed)
    }
}
