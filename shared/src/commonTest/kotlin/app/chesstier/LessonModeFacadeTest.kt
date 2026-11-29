package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.lesson.AskResult
import app.chesstier.lesson.Lesson
import app.chesstier.lesson.LessonStep
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ASK_FEN = "r3k3/8/8/3N4/8/8/8/2R1K3 w - - 0 1"
private const val MATE_FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

/** Lesson mode through the facade, the way the app drives it: start by id, step, answer, practice, finish (#67). */
class LessonModeFacadeTest {
    private val lesson = Lesson(
        "tatica-garfo", "Garfo",
        listOf(
            LessonStep.Explain("Um garfo ataca duas peças."),
            LessonStep.Ask(ASK_FEN, "Mova o cavalo.", setOf(Move.fromUci("d5c7")!!), listOf("dica 1", "dica 2"), "Isso!"),
            LessonStep.Practice("mate", 1),
        ),
    )
    private val mate = Puzzle("p1", MATE_FEN, listOf("a1a8"), 800, setOf(Concept.CHECKMATE))

    private fun facade(
        repo: InMemoryProgressRepository = InMemoryProgressRepository(),
        bank: PuzzleBank = PuzzleBank(listOf(mate)),
    ) = TrainingFacade(
        board = MockChessnutBoard(), progress = repo, random = Random(1), puzzleBank = bank,
        lessons = { id -> lesson.takeIf { it.id == id } },
    )

    private suspend fun TrainingFacade.toAsk() { startLesson("tatica-garfo"); lessonNext() }

    @Test
    fun unknownLessonDoesNotStart() = runTest {
        val f = facade()
        assertFalse(f.startLesson("nao-existe"))
        assertNull(f.lesson.value)
    }

    @Test
    fun startOpensTheFirstStepAndNextAdvances() = runTest {
        val f = facade()
        assertTrue(f.startLesson("tatica-garfo"))
        assertEquals(0, f.lesson.value?.stepIndex)
        assertIs<LessonStep.Explain>(f.lesson.value?.step)
        f.lessonNext()
        assertIs<LessonStep.Ask>(f.lesson.value?.step)
        f.lessonNext() // an ask never yields to next
        assertIs<LessonStep.Ask>(f.lesson.value?.step)
    }

    @Test
    fun wrongAnswersGiveHintsInOrderThenReveal() = runTest {
        val f = facade()
        f.toAsk()
        assertEquals(AskResult.Wrong("dica 1", revealed = false), f.lessonMove("d5b6"))
        assertEquals("dica 1", f.lesson.value?.hint)
        f.lessonMove("d5b4")
        assertEquals("dica 2", f.lesson.value?.hint)
        assertEquals(AskResult.Wrong(null, revealed = true), f.lessonMove("d5b6"))
        assertTrue(f.lesson.value?.revealed == true)
    }

    @Test
    fun correctAnswerAdvancesAndClearsTheHint() = runTest {
        val f = facade()
        f.toAsk()
        f.lessonMove("d5b6")
        assertEquals(AskResult.Correct, f.lessonMove("d5c7"))
        assertIs<LessonStep.Practice>(f.lesson.value?.step)
        assertNull(f.lesson.value?.hint)
    }

    @Test
    fun moveOutsideAnAskStepIsIgnored() = runTest {
        val f = facade()
        assertNull(f.lessonMove("d5c7")) // no lesson
        f.startLesson("tatica-garfo")
        assertNull(f.lessonMove("d5c7")) // explain step
    }

    @Test
    fun practiceStepServesAPuzzleAndSolvingItFinishesAndPresentsTheNode() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.toAsk(); f.lessonMove("d5c7")
        assertEquals("p1", f.lessonPuzzle.value?.puzzleId)
        assertEquals(PuzzleAttempt.Illegal, f.lessonPuzzleMove("a1a1"))
        assertEquals(PuzzleAttempt.Correct(null, solved = true), f.lessonPuzzleMove("a1a8"))
        assertTrue(f.lesson.value?.finished == true)
        assertNull(f.lessonPuzzle.value)
        assertEquals(KnowledgeState.PRESENTED, f.knowledge.value.state("garfo"))
        assertEquals(KnowledgeState.PRESENTED, repo.getKnowledge().state("garfo"))
        assertTrue("p1" in repo.getPuzzleTraining().solved)
    }

    /** AC-TRE-16: a wrong move on a practice puzzle with no Lichess tags is filed under the tactic found on the position, never the lesson title. */
    @Test
    fun acTre16UntaggedPracticePuzzleMistakeUsesTheTacticNotTheLessonTitle() = runTest {
        val f = facade() // `mate` carries a concept but no Lichess tags
        f.toAsk(); f.lessonMove("d5c7")
        assertEquals("p1", f.lessonPuzzle.value?.puzzleId)
        assertEquals(PuzzleAttempt.Wrong, f.lessonPuzzleMove("b2b3"))
        val entry = f.mistakes.value.entries.single { it.fen == MATE_FEN }
        assertEquals("Mate em 1", entry.theme)
        assertEquals("Garfo", entry.source, "the lesson stays as the origin, not as the theme")
    }

    @Test
    fun practiceWithoutPuzzlesInTheBankIsSkipped() = runTest {
        val f = facade(bank = PuzzleBank(emptyList()))
        f.toAsk(); f.lessonMove("d5c7")
        assertTrue(f.lesson.value?.finished == true)
        assertEquals(KnowledgeState.PRESENTED, f.knowledge.value.state("garfo"))
    }

    @Test
    fun leavingMidLessonMarksNothing() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.toAsk()
        f.endLesson()
        assertNull(f.lesson.value)
        assertEquals(KnowledgeState.LOCKED, f.knowledge.value.state("garfo"))
        assertEquals(KnowledgeState.LOCKED, repo.getKnowledge().state("garfo"))
    }

    @Test
    fun hintOnAPracticePuzzleComesFromThePuzzleSession() = runTest {
        val f = facade()
        f.toAsk(); f.lessonMove("d5c7")
        assertEquals(f.lessonPuzzleHint(), f.lessonPuzzle.value?.hint)
        assertTrue(f.lessonPuzzleHint() != null)
    }
}
