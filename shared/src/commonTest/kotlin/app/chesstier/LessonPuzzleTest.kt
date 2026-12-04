package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

/** Puzzle stops of the trail (#255): each solved position counts, the last one finishes the stop. */
class LessonPuzzleTest {
    private val trail = TutorLessons.SARAH
    private val stop = trail.lessons[7] // stop 8: mate in one, 15 positions
    private val bank = PuzzleBank((1..20).map { Puzzle("m$it", FEN, listOf("a1a8"), 800 + it, setOf(Concept.CHECKMATE)) })

    private suspend fun facade(completed: Int = 7, bank: PuzzleBank = this.bank): TrainingFacade {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveLessonProgress("sarah", LessonProgress(completed, firstSteps = true))
        return TrainingFacade(board = MockChessnutBoard(), progress = repo, random = Random(1), lessonPacks = { bank.asSarahPack() })
            .also { it.initialize() }
    }

    @Test
    fun solvingAPositionCountsOnTheStop() = runTest {
        val f = facade()
        assertTrue(f.startTrailPuzzle(stop, trail))
        f.puzzleMove("a1a8")
        assertEquals(1, f.trail.value.positionsSolved)
    }

    @Test
    fun solvingEveryPositionFinishesTheStop() = runTest {
        val f = facade()
        repeat((stop.kind as LessonFormat.Puzzles).positions) {
            assertTrue(f.startTrailPuzzle(stop, trail))
            f.puzzleMove("a1a8")
        }
        assertEquals(LessonProgress(completed = 8), f.trail.value)
        assertEquals(LessonProgress(completed = 8), f.trailProgress())
    }

    @Test
    fun finishingTheLastPositionReportsTheCompletionWithEloOnce() = runTest {
        val f = facade()
        val positions = (stop.kind as LessonFormat.Puzzles).positions
        val before = f.profile.value.estimatedRating
        repeat(positions - 1) {
            assertTrue(f.startTrailPuzzle(stop, trail))
            f.puzzleMove("a1a8")
            assertEquals(null, f.lessonCompletion.value)
        }
        assertTrue(f.startTrailPuzzle(stop, trail))
        f.puzzleMove("a1a8")
        val done = f.lessonCompletion.value!!
        assertEquals("sarah" to stop.number, done.tutorId to done.number)
        assertEquals(before + app.chesstier.journey.EloRules.LESSON_WIN_GAIN, f.profile.value.estimatedRating)
        assertEquals(app.chesstier.journey.EloRules.LESSON_WIN_GAIN, done.elo?.delta)
        f.dismissLessonCompletion()
        assertEquals(null, f.lessonCompletion.value)
    }

    @Test
    fun aStopThatIsNotTheCurrentOneCannotStart() = runTest {
        assertFalse(facade(completed = 3).startTrailPuzzle(stop, trail))
    }

    @Test
    fun emptyBankDoesNotStart() = runTest {
        assertFalse(facade(bank = PuzzleBank(emptyList())).startTrailPuzzle(stop, trail))
    }

    @Test
    fun leavingUnsolvedKeepsTheCount() = runTest {
        val f = facade()
        f.startTrailPuzzle(stop, trail)
        f.endPuzzle()
        assertEquals(0, f.trail.value.positionsSolved)
    }

    @Test
    fun aThemeWithItsOwnPositionsGetsPuzzles() = runTest {
        val knights = trail.lessons[0]
        val f = facade(completed = 0)
        assertTrue(f.startTrailPuzzle(knights, trail))
        f.puzzleMove("a1a8")
        assertEquals(1, f.trail.value.positionsSolved)
    }

    @Test
    fun theSamePuzzleIsNotRepeatedWithinAStop() = runTest {
        val f = facade()
        val ids = (1..3).map {
            f.startTrailPuzzle(stop, trail)
            f.puzzleRun.value!!.puzzleId.also { f.puzzleMove("a1a8") }
        }
        assertEquals(3, ids.toSet().size)
    }

    // QA #678 (atalho puzzle/N?solve=1): o roteiro precisa chegar em "Próxima posição" sem saber a posição sorteada.
    @Test
    fun solveOpenPuzzlePlaysTheWholeLineAndCountsAsSolved() = runTest {
        val line = PuzzleBank(listOf(Puzzle("two", FEN, listOf("b2b7", "h7h6", "a1a8"), 800, setOf(Concept.CHECKMATE))))
        val f = facade(bank = line)
        assertTrue(f.startTrailPuzzle(stop, trail))
        assertEquals("a8", f.solveOpenPuzzle())
        assertTrue(f.puzzleRun.value!!.solved)
        assertEquals(1, f.trail.value.positionsSolved)
    }

    @Test
    fun solveOpenPuzzleWithoutAnOpenPuzzleDoesNothing() = runTest {
        val f = facade()
        assertEquals(null, f.solveOpenPuzzle())
        assertEquals(0, f.trail.value.positionsSolved)
    }
}

/** #353: an unfinished game (e.g. restored at launch) must not make a lesson say "no puzzles available". */
class LessonPuzzleWithGameOnTest {
    private val trail = TutorLessons.SARAH
    private val stop = trail.lessons.first()
    private val bank = PuzzleBank((1..20).map { Puzzle("m$it", FEN, listOf("a1a8"), 800 + it, setOf(Concept.CHECKMATE)) })

    @Test
    fun lessonOpensEvenWithAnUnfinishedGameOnTheBoard() = runTest {
        val f = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { bank.asSarahPack() }).also { it.initialize(); it.completeFirstSteps() }
        f.startGame(app.chesstier.game.PlayerColor.WHITE)
        assertTrue(f.gameActive.value, "precondition: a game is on")
        assertTrue(f.startTrailPuzzle(stop, trail), "lesson 1 must open with a game left open")
        assertEquals(false, f.gameActive.value)
    }
}
