package app.chesstier.lesson

import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleRating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonPracticeTest {
    private val fen = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"
    private fun mv(uci: String) = checkNotNull(Move.fromUci(uci))
    private fun puzzle(id: String, rating: Int, vararg c: Concept) = Puzzle(id, fen, listOf("a1a8"), rating, c.toSet())
    private val bank = PuzzleBank(listOf(
        puzzle("m1", 1500, Concept.CHECKMATE), puzzle("m2", 1500, Concept.CHECKMATE),
        puzzle("m3", 1500, Concept.CHECKMATE), puzzle("f1", 1500, Concept.FORK),
    ))
    private fun lesson(theme: String, count: Int) =
        Lesson("tatica-garfo", "Garfo", listOf(LessonStep.Practice(theme, count)))
    private fun practice(theme: String = "mate", count: Int = 2, solved: Set<String> = emptySet()) =
        checkNotNull(LessonRunner.start(lesson(theme, count)).practice(bank, PuzzleRating(), solved))

    @Test fun `only a practice step has a practice`() {
        val l = Lesson("x", "X", listOf(LessonStep.Explain("a"), LessonStep.Practice("mate", 3)))
        assertNull(LessonRunner.start(l).practice(bank, PuzzleRating(), emptySet()))
    }

    @Test fun `serves puzzles of the theme and finishes after count`() {
        val p = practice(count = 2)
        assertEquals("m1", p.session?.puzzle?.id)
        assertEquals(PuzzleAttempt.Correct(null, solved = true), p.attempt(mv("a1a8")))
        p.advance()
        assertEquals("m2", p.session?.puzzle?.id)
        assertFalse(p.finished)
        p.attempt(mv("a1a8")); p.advance()
        assertTrue(p.finished)
        assertNull(p.session)
        assertEquals(listOf(PracticeResult("m1", true), PracticeResult("m2", true)), p.results)
    }

    @Test fun `skips puzzles already solved`() {
        assertEquals("m2", practice(solved = setOf("m1")).session?.puzzle?.id)
    }

    @Test fun `a mistake or hint makes the result not clean and lowers the rating gain`() {
        val p = practice(count = 1)
        assertEquals(PuzzleAttempt.Wrong, p.attempt(mv("a1a2")))
        p.attempt(mv("a1a8")); p.advance()
        assertEquals(listOf(PracticeResult("m1", false)), p.results)
        assertTrue(p.rating.rating < PuzzleRating().rating)
    }

    @Test fun `a clean solve raises the rating`() {
        val p = practice(count = 1)
        p.attempt(mv("a1a8")); p.advance()
        assertTrue(p.rating.rating > PuzzleRating().rating)
    }

    @Test fun `ends early when the bank runs out of puzzles`() {
        val p = practice(theme = "fork", count = 3)
        p.attempt(mv("a1a8")); p.advance()
        assertTrue(p.finished)
        assertEquals(1, p.results.size)
    }

    @Test fun `unknown theme or empty bank is finished at once so the lesson can go on`() {
        assertTrue(practice(theme = "nonsense").finished)
        assertIs<LessonStep.Practice>(LessonRunner.start(lesson("mate", 3)).step)
    }

    @Test fun `advance before solving does nothing`() {
        val p = practice(count = 1)
        p.advance()
        assertEquals("m1", p.session?.puzzle?.id)
    }

    @Test fun `hint is forwarded to the session`() {
        val p = practice()
        assertIs<app.chesstier.puzzle.PuzzleHint.Theme>(p.hint())
    }

    @Test fun `a hint makes the result not clean and updates the rating like a mistake`() {
        val p = practice(count = 1)
        assertIs<app.chesstier.puzzle.PuzzleHint.Theme>(p.hint())
        p.attempt(mv("a1a8")); p.advance()
        assertEquals(listOf(PracticeResult("m1", false)), p.results)
        assertEquals(PuzzleRating().after(1500, solvedClean = false), p.rating)
    }

    private fun bankWith(unplayable: Puzzle) = PuzzleBank(listOf(unplayable, puzzle("ok", 1550, Concept.CHECKMATE)))
    private fun practiceOn(b: PuzzleBank, count: Int) =
        checkNotNull(LessonRunner.start(lesson("mate", count)).practice(b, PuzzleRating(), emptySet()))

    @Test fun `an unplayable puzzle is skipped and the next one is served without counting`() {
        val p = practiceOn(bankWith(Puzzle("bad", fen, listOf("zzzz"), 1500, setOf(Concept.CHECKMATE))), count = 1)
        assertEquals("ok", p.session?.puzzle?.id)
        p.attempt(mv("a1a8")); p.advance()
        assertTrue(p.finished)
        assertEquals(listOf(PracticeResult("ok", true)), p.results)
    }

    @Test fun `a bank with only unplayable puzzles finishes with no results`() {
        val bad = Puzzle("bad", "not a fen", listOf("a1a8"), 1500, setOf(Concept.CHECKMATE))
        val p = practiceOn(PuzzleBank(listOf(bad)), count = 2)
        assertTrue(p.finished)
        assertTrue(p.results.isEmpty())
    }
}
