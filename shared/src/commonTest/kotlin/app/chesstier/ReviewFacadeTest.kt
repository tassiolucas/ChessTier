package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.lessons.LessonProgress
import app.chesstier.platform.TimeSource
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleTraining
import app.chesstier.puzzle.ReviewEntry
import app.chesstier.puzzle.ThemeReview
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DAY_MS = 86_400_000L
private const val FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

/** Spaced review from the free-play tab (#309): same scheduler and PuzzleSession as before, new entry point. */
class ReviewFacadeTest {
    private val now = 20_000L * DAY_MS + 1_000
    private val bank = PuzzleBank(listOf(
        Puzzle("f1", FEN, listOf("a1a8"), 900, setOf(Concept.FORK)),
        Puzzle("f2", FEN, listOf("a1a8"), 950, setOf(Concept.FORK)),
        Puzzle("k1", FEN, listOf("a1a8"), 1000, setOf(Concept.PIN)),
        Puzzle("m1", FEN, listOf("a1a8"), 1000, setOf(Concept.CHECKMATE)),
    ))

    private suspend fun facade(vararg due: String): TrainingFacade {
        val repo = InMemoryProgressRepository()
        repo.saveLessonProgress("raffi", LessonProgress(completed = 2)) // fork and pin seen; checkmate not
        repo.savePuzzleTraining(PuzzleTraining(reviews = due.map { ReviewEntry(it, 0, 19_999L) }, solved = due.toSet()))
        return TrainingFacade(board = MockChessnutBoard(), progress = repo, random = Random(1), puzzleBank = bank, time = TimeSource { now })
            .also { it.initialize() }
    }

    @Test
    fun themesListSeenOnesWithTheirDueReviews() = runTest {
        val f = facade("f2", "f1", "m1")
        assertEquals(listOf(ThemeReview(Concept.FORK, listOf("f1", "f2")), ThemeReview(Concept.PIN, emptyList())), f.reviewThemes())
    }

    @Test
    fun reviewOpensTheDueOneOfTheThemeAndSolvingItPushesItToTheNextInterval() = runTest {
        val f = facade("f1", "k1")
        assertTrue(f.startReview(Concept.PIN))
        assertEquals("k1", f.puzzleRun.value?.puzzleId)
        f.puzzleMove("a1a8")
        // Clean on review: it moves to the next interval (3 days) instead of staying due.
        assertEquals(ReviewEntry("k1", stage = 1, dueDay = 20_003L), f.puzzleTraining.value.reviews.first { it.puzzleId == "k1" })
        assertEquals(listOf(ThemeReview(Concept.FORK, listOf("f1")), ThemeReview(Concept.PIN, emptyList())), f.reviewThemes())
    }

    @Test
    fun reviewAllTakesTheOldestDueOfAnySeenTheme() = runTest {
        val f = facade("f2", "k1")
        assertTrue(f.startReview())
        assertEquals("f2", f.puzzleRun.value?.puzzleId)
    }

    @Test
    fun nothingDueOpensNothing() = runTest {
        val f = facade("m1") // due, but its theme was never seen
        assertFalse(f.startReview())
        assertFalse(f.startReview(Concept.FORK))
        assertNull(f.puzzleRun.value)
    }
}
