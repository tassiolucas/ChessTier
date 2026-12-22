package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engagement.StepKind
import app.chesstier.engagement.UtcOffset
import app.chesstier.insight.Concept
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.platform.TimeSource
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** AC-TRE-19/20/21: o Treino de hoje fecha pelos fluxos reais do app (revisão de erro, lição do andar) e cumpre a meta do dia. */
class EngagementFacadeTest {
    private val day = 86_400_000L
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private var now = 20_441 * day + 12 * 3_600_000L
    private val store = InMemoryKeyValueStore()

    private suspend fun newFacade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(7), boardStore = store, time = TimeSource { now },
        utcOffset = UtcOffset { 0L },
        puzzleBank = PuzzleBank(listOf(Puzzle("p1", scholar, listOf("h5f7"), 1000, setOf(Concept.CHECKMATE)))),
    ).also { it.initialize() }

    @Test fun `AC-TRE-19 the plan has the due mistake and the lesson of the current floor`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Mate em 1")
        val plan = facade.todayPlan(puzzleId = "daily-1")
        assertNotNull(plan.reviewId)
        assertEquals("daily-1", plan.puzzleId)
        assertEquals("lesson:1:1", plan.floorRef)
    }

    @Test fun `AC-TRE-19 without a mistake the plan has no review step`() = runBlocking {
        assertEquals(null, newFacade().todayPlan("daily-1").reviewId)
    }

    @Test fun `AC-TRE-20 solving the reviewed mistake and the first lesson and the daily puzzle closes the day`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Mate em 1")
        facade.engagement.startWorkout(facade.todayPlan("daily-1"))
        assertTrue(facade.openMistakeReview(null))
        facade.puzzleMove("h5f7")
        assertEquals(listOf(true, false, false), facade.engagement.workout.value!!.steps.map { it.done })
        facade.completeFirstSteps() // Sarah's lesson 1 of floor 1
        assertEquals(listOf(true, false, true), facade.engagement.workout.value!!.steps.map { it.done })
        assertEquals(0, facade.engagement.streak.value.current)
        facade.engagement.stepDone(StepKind.PUZZLE) // the Puzzle do dia screen reports it
        assertTrue(facade.engagement.workout.value!!.completed)
        assertEquals(1, facade.engagement.streak.value.current)
    }

    @Test fun `AC-TRE-21 the streak is saved with the progress and is there after a restart`() = runBlocking {
        val facade = newFacade()
        facade.engagement.startWorkout(facade.todayPlan("daily-1").copy(reviewId = null, floorRef = null))
        facade.engagement.stepDone(StepKind.PUZZLE)
        assertEquals(1, newFacade().engagement.streak.value.current)
    }

    @Test fun `AC-TRE-20 a lesson done on another day than the workout does not close it`() = runBlocking {
        val facade = newFacade()
        facade.engagement.startWorkout(facade.todayPlan("daily-1"))
        now += day
        facade.completeFirstSteps()
        assertEquals(null, facade.engagement.workout.value) // yesterday's workout is gone
    }

    // --- #974 / #976: Início → aulas com onboarding, treino de iniciante ---

    @Test fun `AC-AUL-46 the first way into the lessons from Inicio is Sarah video, the second goes straight to the lesson`() = runBlocking {
        val facade = newFacade()
        assertEquals(app.chesstier.navigation.Destination.IntroVideo("sarah"), facade.lessonsGate("sarah"))
        facade.markIntroVideoSeen("sarah") // o vídeo e a apresentação terminaram
        assertEquals(null, facade.lessonsGate("sarah"))
    }

    @Test fun `AC-TRE-30 a beginner without mistakes has two steps, puzzle and floor lesson, and closing both meets the goal`() = runBlocking {
        val facade = newFacade()
        facade.engagement.startWorkout(facade.todayPlan("daily-1"))
        assertEquals(listOf(StepKind.PUZZLE, StepKind.FLOOR), facade.engagement.workout.value!!.steps.map { it.kind })
        facade.engagement.stepDone(StepKind.PUZZLE)
        assertTrue(facade.engagement.workout.value!!.completed.not())
        facade.engagement.stepDone(StepKind.FLOOR)
        assertTrue(facade.engagement.workout.value!!.completed)
    }

    @Test fun `AC-TRE-29 the tank Elo of a new player is 0`() = runBlocking {
        assertEquals(0, newFacade().tankElo())
    }
}
