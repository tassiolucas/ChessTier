package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engagement.StepKind
import app.chesstier.engagement.UtcOffset
import app.chesstier.insight.Concept
import app.chesstier.lesson.Lesson
import app.chesstier.lesson.LessonStep
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.platform.TimeSource
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AC-TRE-24: cada ação do app paga o XP certo pelos fluxos reais; AC-TRE-23: o XP fica com o progresso. */
class XpFacadeTest {
    private val day = 86_400_000L
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private var now = 20_441 * day + 12 * 3_600_000L
    private val store = InMemoryKeyValueStore()
    private val askLesson = Lesson("t1", "O mate do pastor", listOf(LessonStep.Ask(scholar, "Qual lance?", setOf(Move.fromUci("h5f7")!!), listOf("Olhe f7"), "Isso")))

    private suspend fun newFacade(dev: Boolean = false) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(7), boardStore = store, time = TimeSource { now },
        utcOffset = UtcOffset { 0L }, lessons = { if (it == "t1") askLesson else null },
        puzzleBank = PuzzleBank(listOf(Puzzle("p1", scholar, listOf("h5f7"), 1000, setOf(Concept.CHECKMATE)))),
    ).also { it.initialize(); if (dev) { it.onDevShake(); it.confirmDevMode() } }

    private fun wrongMove(): String =
        ChessGame.fromFen(scholar).legalMoves().map { it.uci() }.first { it != "h5f7" }

    @Test fun `AC-TRE-24 a right move in a lesson pays 2 xp and a wrong one pays nothing`() = runBlocking {
        val f = newFacade()
        f.startLesson("t1")
        f.lessonMove(wrongMove())
        assertEquals(0L, f.xp.total.value)
        f.lessonMove("h5f7")
        assertEquals(2L, f.xp.total.value)
    }

    @Test fun `AC-TRE-24 a puzzle solved in the training pays the move and the puzzle`() = runBlocking {
        val f = newFacade()
        f.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Mate em 1")
        assertTrue(f.openMistakeReview(null))
        f.puzzleMove(wrongMove())
        assertEquals(0L, f.xp.total.value)
        f.puzzleMove("h5f7")
        assertEquals(2L + 15L, f.xp.total.value)
        assertEquals(17, f.xp.gain.value?.amount)
    }

    @Test fun `AC-TRE-24 finishing Primeiros passos is a lesson won and pays 30`() = runBlocking {
        val f = newFacade()
        f.completeFirstSteps()
        assertEquals(30L, f.xp.total.value)
    }

    @Test fun `AC-TRE-24 stars collected pay 5 each`() = runBlocking {
        val f = newFacade()
        f.onStarsCollected(3)
        assertEquals(15L, f.xp.total.value)
    }

    @Test fun `AC-TRE-24 the first day of the workout pays 50 and the streak kept only pays from the second day`() = runBlocking {
        val f = newFacade()
        f.engagement.startWorkout(f.todayPlan("d").copy(reviewId = null, floorRef = null))
        f.engagement.stepDone(StepKind.PUZZLE)
        assertEquals(50L, f.xp.total.value) // dia 1: ofensiva de 1 dia, ainda não "mantida"
        now += day
        f.engagement.startWorkout(f.todayPlan("d").copy(reviewId = null, floorRef = null))
        f.engagement.stepDone(StepKind.PUZZLE)
        assertEquals(50L + 50L + 10L, f.xp.total.value)
    }

    @Test fun `AC-TRE-24 the same day pays the workout once`() = runBlocking {
        val f = newFacade()
        f.engagement.startWorkout(f.todayPlan("d").copy(reviewId = null, floorRef = null))
        f.engagement.stepDone(StepKind.PUZZLE); f.engagement.stepDone(StepKind.PUZZLE)
        assertEquals(50L, f.xp.total.value)
    }

    @Test fun `AC-TRE-23 the xp is there after a restart`() = runBlocking {
        newFacade().completeFirstSteps()
        assertEquals(30L, newFacade().xp.total.value)
    }

    @Test fun `AC-TRE-24 Dev Mode pays no xp`() = runBlocking {
        val f = newFacade(dev = true)
        f.startLesson("t1"); f.lessonMove("h5f7"); f.completeFirstSteps(); f.onStarsCollected(2)
        assertEquals(0L, f.xp.total.value)
    }
}
