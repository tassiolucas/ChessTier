package app.chesstier.engagement

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** O que o cartão "Treino de hoje" da Início mostra (AC-TRE-19, AC-TRE-20, AC-TRE-21). */
class TodayCardStateTest {
    private val plan = WorkoutPlan("m1", "p1", "lesson:1:1")

    @Test fun `AC-TRE-19 before the workout starts the card invites to begin`() {
        val card = TodayCardState.of(null, Streak(), today = 10)
        assertFalse(card.started)
        assertFalse(card.completed)
        assertNull(card.nextKind)
    }

    @Test fun `AC-TRE-19 the card says which step is next, counting from one`() {
        val w = TodayWorkout.of(10, plan).done(StepKind.REVIEW)
        val card = TodayCardState.of(w, Streak(), 10)
        assertTrue(card.started)
        assertEquals(2, card.stepNumber)
        assertEquals(3, card.total)
        assertEquals(StepKind.PUZZLE, card.nextKind)
    }

    @Test fun `AC-TRE-20 a finished workout shows as done and has no next step`() {
        val w = TodayWorkout.of(10, plan).done(StepKind.REVIEW).done(StepKind.PUZZLE).done(StepKind.FLOOR)
        val card = TodayCardState.of(w, Streak().recordGoalMet(10), 10)
        assertTrue(card.completed)
        assertNull(card.nextKind)
        assertTrue(card.goalMet)
    }

    @Test fun `AC-TRE-21 the streak shown is zero once it can no longer be saved and at risk while today is open`() {
        val s = Streak().recordGoalMet(10).recordGoalMet(11)
        val open = TodayCardState.of(null, s, 12)
        assertEquals(2, open.streak)
        assertTrue(open.atRisk)
        assertEquals(0, TodayCardState.of(null, s, 14).streak)
        assertFalse(TodayCardState.of(null, s, 14).atRisk)
    }

    @Test fun `AC-TRE-22 the card carries the freezes in stock`() {
        val s = (0 until 7).fold(Streak()) { acc, i -> acc.recordGoalMet(10L + i) }
        assertEquals(1, TodayCardState.of(null, s, 17).freezes)
    }

    @Test fun `AC-TRE-19 a workout from another day is ignored`() {
        val card = TodayCardState.of(TodayWorkout.of(9, plan), Streak(), 10)
        assertFalse(card.started)
    }
}
