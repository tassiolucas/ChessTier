package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.platform.TimeSource
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleBankLoader
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleRating
import app.chesstier.puzzle.PuzzleTraining
import app.chesstier.puzzle.ReviewEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DAY_MS = 86_400_000L
private const val FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

/** Puzzle mode through the facade, the way the app drives it: start by theme, play, hint, end (#66). */
@OptIn(ExperimentalCoroutinesApi::class)
class PuzzleModeFacadeTest {
    private val now = 20_000L * DAY_MS + 1_000
    private val mateIn1 = Puzzle("p1", FEN, listOf("a1a8"), 800, setOf(Concept.CHECKMATE))
    // Ra7, ...Kf8, Rb8#
    private val mateIn2 = Puzzle("p3", FEN, listOf("a1a7", "g8f8", "b2b8"), 1200, setOf(Concept.CHECKMATE))
    private val fork = Puzzle("pf", FEN, listOf("a1a8"), 1500, setOf(Concept.FORK))

    private fun facade(
        repo: InMemoryProgressRepository = InMemoryProgressRepository(),
        bank: PuzzleBank = PuzzleBank(listOf(mateIn1, mateIn2, fork)),
        loader: PuzzleBankLoader? = null,
    ) = TrainingFacade(
        board = MockChessnutBoard(),
        progress = repo,
        random = Random(1),
        puzzleBank = bank,
        puzzleBankLoader = loader,
        time = TimeSource { now },
    )

    private suspend fun TrainingFacade.play(vararg uci: String) = uci.map { puzzleMove(it) }

    @Test
    fun startOpensTheClosestRatedPuzzleOfTheTheme() = runTest {
        val f = facade()
        assertTrue(f.startPuzzle(Concept.CHECKMATE))
        val run = f.puzzleRun.value
        assertEquals("p3", run?.puzzleId) // 1500 start rating: 1200 is nearer than 800
        assertEquals(FEN, run?.fen)
        assertEquals(setOf(Concept.CHECKMATE), run?.concepts)
    }

    @Test
    fun noPuzzleLeftForTheThemeReturnsFalseAndOpensNothing() = runTest {
        val f = facade(bank = PuzzleBank(emptyList()))
        assertFalse(f.startPuzzle(Concept.PIN))
        assertNull(f.puzzleRun.value)
    }

    @Test
    fun cleanSolveRaisesRatingMarksSolvedAndSurvivesRestart() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.startPuzzle(Concept.CHECKMATE)
        val results = f.play("a1a7", "b2b8")
        assertEquals(Move.fromUci("g8f8"), (results[0] as PuzzleAttempt.Correct).reply)
        assertEquals(PuzzleAttempt.Correct(null, solved = true), results[1])
        assertTrue(f.puzzleRun.value?.solved == true)
        val saved = repo.getPuzzleTraining()
        assertTrue(saved.rating.rating > 1500.0)
        assertEquals(setOf("p3"), saved.solved)
        assertTrue(saved.reviews.isEmpty())
        assertEquals(saved, f.puzzleTraining.value)
    }

    @Test
    fun solvedPuzzleIsNotServedAgain() = runTest {
        val f = facade()
        f.startPuzzle(Concept.CHECKMATE)
        f.play("a1a7", "b2b8")
        assertTrue(f.startPuzzle(Concept.CHECKMATE))
        assertEquals("p1", f.puzzleRun.value?.puzzleId)
    }

    @Test
    fun aMistakeSchedulesAReviewForTomorrowAndLowersRating() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.startPuzzle(Concept.CHECKMATE)
        assertEquals(PuzzleAttempt.Wrong, f.puzzleMove("a1a2"))
        assertEquals(1, f.puzzleRun.value?.mistakes)
        f.play("a1a7", "b2b8")
        val saved = repo.getPuzzleTraining()
        assertEquals(listOf(ReviewEntry("p3", stage = 0, dueDay = 20_001L)), saved.reviews)
        assertTrue(saved.rating.rating < 1500.0)
    }

    @Test
    fun hintsComeInStepsAndCountAgainstACleanSolve() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.startPuzzle(Concept.CHECKMATE)
        assertIs<PuzzleHint.Theme>(f.puzzleHint())
        assertIs<PuzzleHint.FromSquare>(f.puzzleHint())
        assertEquals(PuzzleHint.FullMove(Move.fromUci("a1a7")!!), f.puzzleHint())
        assertNull(f.puzzleHint())
        assertEquals(3, f.puzzleRun.value?.hintsUsed)
        f.play("a1a7", "b2b8")
        assertEquals(listOf("p3"), repo.getPuzzleTraining().reviews.map { it.puzzleId })
    }

    @Test
    fun alternativeMateIsAcceptedAsSolved() = runTest {
        val f = facade(bank = PuzzleBank(listOf(Puzzle("pm", FEN, listOf("b2b8"), 800, setOf(Concept.CHECKMATE)))))
        f.startPuzzle(Concept.CHECKMATE)
        assertEquals(PuzzleAttempt.Correct(null, solved = true), f.puzzleMove("a1a8"))
    }

    @Test
    fun endingBeforeSolvingCountsAsFailedAndClosesThePuzzle() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.startPuzzle(Concept.CHECKMATE)
        f.endPuzzle()
        assertNull(f.puzzleRun.value)
        val saved = repo.getPuzzleTraining()
        assertEquals(listOf("p3"), saved.reviews.map { it.puzzleId })
        assertTrue(saved.rating.rating < 1500.0)
        assertTrue(saved.solved.isEmpty())
    }

    @Test
    fun endingASolvedPuzzleOrWithoutOneChangesNothing() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.endPuzzle()
        f.startPuzzle(Concept.CHECKMATE)
        f.play("a1a7", "b2b8")
        val before = repo.getPuzzleTraining()
        f.endPuzzle()
        f.endPuzzle()
        assertEquals(before, repo.getPuzzleTraining())
        assertNull(f.puzzleRun.value)
    }

    @Test
    fun moveWithoutAPuzzleOrIllegalIsNotAMistake() = runTest {
        val f = facade()
        assertNull(f.puzzleMove("a1a8"))
        f.startPuzzle(Concept.CHECKMATE)
        assertEquals(PuzzleAttempt.Illegal, f.puzzleMove("a1a1"))
        assertEquals(PuzzleAttempt.Illegal, f.puzzleMove("zzzz"))
        assertEquals(0, f.puzzleRun.value?.mistakes)
    }

    @Test
    fun aDueReviewOfTheThemeComesBeforeTheClosestRated() = runTest {
        val repo = InMemoryProgressRepository()
        repo.savePuzzleTraining(
            PuzzleTraining(reviews = listOf(ReviewEntry("p1", 0, 19_999L)), solved = setOf("p1")),
        )
        val f = facade(repo)
        f.initialize()
        f.startPuzzle(Concept.CHECKMATE)
        assertEquals("p1", f.puzzleRun.value?.puzzleId)
    }

    @Test
    fun aReviewNotDueYetWaits() = runTest {
        val repo = InMemoryProgressRepository()
        repo.savePuzzleTraining(
            PuzzleTraining(reviews = listOf(ReviewEntry("p1", 0, 20_001L)), solved = setOf("p1")),
        )
        val f = facade(repo)
        f.initialize()
        f.startPuzzle(Concept.CHECKMATE)
        assertEquals("p3", f.puzzleRun.value?.puzzleId)
    }

    @Test
    fun savedRatingIsUsedToPickAndSurvivesRestart() = runTest {
        val repo = InMemoryProgressRepository()
        repo.savePuzzleTraining(PuzzleTraining(rating = PuzzleRating(900.0, 100.0)))
        val f = facade(repo)
        f.initialize()
        f.startPuzzle(Concept.CHECKMATE)
        assertEquals("p1", f.puzzleRun.value?.puzzleId) // 800 is nearer to 900 than 1200
    }

    @Test
    fun bankLoadedInTheBackgroundIsUsedOnceReady() = runTest {
        val tsv = "p1\t6k1/5ppp/8/8/8/8/1R6/R3K3 b - - 0 1\tg8h8 a1a8\t800\tmate mateIn1\n"
        val loader = PuzzleBankLoader(read = { tsv }, dispatcher = StandardTestDispatcher(testScheduler))
        val f = facade(bank = PuzzleBank(emptyList()), loader = loader)
        f.initialize()
        assertFalse(f.startPuzzle(Concept.CHECKMATE))
        advanceUntilIdle()
        assertTrue(f.startPuzzle(Concept.CHECKMATE))
        assertEquals("p1", f.puzzleRun.value?.puzzleId)
    }
}
