package app.chesstier.engagement

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.platform.TimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Treino de hoje, meta diária e ofensiva com relógio e fuso falsos: AC-TRE-19, AC-TRE-20, AC-TRE-21, AC-TRE-22. */
class EngagementTrackerTest {
    private val hour = 3_600_000L
    private val day = 24 * hour
    // 2026-12-19T12:00:00Z
    private val noon = 20_441L * day + 12 * hour

    private class Fake(var now: Long, var offset: Long = 0L)

    private fun tracker(fake: Fake, store: InMemoryKeyValueStore = InMemoryKeyValueStore()) =
        EngagementTracker(store, TimeSource { fake.now }, UtcOffset { fake.offset })

    private val plan = WorkoutPlan(reviewId = "m1", puzzleId = "p1", floorRef = "lesson:3:2")

    private fun EngagementTracker.finishAll() {
        stepDone(StepKind.REVIEW); stepDone(StepKind.PUZZLE); stepDone(StepKind.FLOOR)
    }

    @Test
    fun `AC-TRE-19 the workout has review then puzzle then floor and says which step is next`() {
        val t = tracker(Fake(noon))
        val w = t.startWorkout(plan)
        assertEquals(listOf(StepKind.REVIEW, StepKind.PUZZLE, StepKind.FLOOR), w.steps.map { it.kind })
        assertEquals(3, w.total)
        assertEquals(0, w.doneCount)
        assertEquals(StepKind.REVIEW, w.nextStep?.kind)
        t.stepDone(StepKind.REVIEW)
        assertEquals(1, t.workout.value?.doneCount)
        assertEquals(StepKind.PUZZLE, t.workout.value?.nextStep?.kind)
    }

    @Test
    fun `AC-TRE-19 without a due mistake the workout has two steps`() {
        val w = tracker(Fake(noon)).startWorkout(plan.copy(reviewId = null))
        assertEquals(listOf(StepKind.PUZZLE, StepKind.FLOOR), w.steps.map { it.kind })
        assertEquals(2, w.total)
    }

    @Test
    fun `AC-TRE-19 reopening the app the same day gives the same workout, not a new one`() {
        val fake = Fake(noon)
        val store = InMemoryKeyValueStore()
        tracker(fake, store).apply { startWorkout(plan); stepDone(StepKind.REVIEW) }
        val again = tracker(fake, store).startWorkout(plan.copy(reviewId = "other"))
        assertEquals("m1", again.steps.first().ref)
        assertEquals(1, again.doneCount)
    }

    @Test
    fun `AC-TRE-20 only closing every step meets the goal`() {
        val t = tracker(Fake(noon))
        t.startWorkout(plan)
        t.stepDone(StepKind.REVIEW); t.stepDone(StepKind.PUZZLE)
        assertFalse(t.workout.value!!.completed)
        assertEquals(0, t.streak.value.current)
        t.stepDone(StepKind.FLOOR)
        assertTrue(t.workout.value!!.completed)
        assertEquals(1, t.streak.value.current)
    }

    @Test
    fun `AC-TRE-20 finishing twice in the same day counts once`() {
        val t = tracker(Fake(noon))
        t.startWorkout(plan)
        t.finishAll(); t.finishAll()
        t.startWorkout(plan)
        t.finishAll()
        assertEquals(1, t.streak.value.current)
    }

    @Test
    fun `AC-TRE-20 a step done that is not in the workout is ignored`() {
        val t = tracker(Fake(noon))
        t.startWorkout(plan.copy(reviewId = null))
        t.stepDone(StepKind.REVIEW)
        assertEquals(0, t.workout.value?.doneCount)
    }

    @Test
    fun `AC-TRE-20 a step done with no workout started does nothing`() {
        val t = tracker(Fake(noon))
        t.stepDone(StepKind.PUZZLE)
        assertNull(t.workout.value)
        assertEquals(0, t.streak.value.current)
    }

    @Test
    fun `AC-TRE-20 the day turns at local midnight of the device, not at UTC`() {
        // 2026-12-20T02:30Z is still Dec 19 in Brasília (UTC-3) and already Dec 20 in UTC.
        val fake = Fake(20_442L * day + 2 * hour + 30 * 60_000L, offset = -3 * hour)
        val t = tracker(fake)
        val before = t.today()
        fake.offset = 0
        assertEquals(before + 1, t.today())
        fake.offset = -3 * hour
        fake.now += 30 * 60_000L // 03:00Z = 00:00 local: the new day
        assertEquals(before + 1, t.today())
    }

    @Test
    fun `AC-TRE-20 a new day brings a new workout and the old one is gone`() {
        val fake = Fake(noon)
        val t = tracker(fake)
        t.startWorkout(plan)
        t.stepDone(StepKind.REVIEW)
        fake.now += day
        t.refresh()
        assertNull(t.workout.value)
        assertEquals(0, t.startWorkout(plan).doneCount)
    }

    @Test
    fun `AC-TRE-20 a step done after midnight does not complete yesterday's workout`() {
        val fake = Fake(noon)
        val t = tracker(fake)
        t.startWorkout(plan)
        t.stepDone(StepKind.REVIEW); t.stepDone(StepKind.PUZZLE)
        fake.now += day
        t.stepDone(StepKind.FLOOR)
        assertEquals(0, t.streak.value.current)
    }

    @Test
    fun `AC-TRE-21 consecutive days grow the streak and a skipped day loses it`() {
        val fake = Fake(noon)
        val t = tracker(fake)
        repeat(3) { t.startWorkout(plan); t.finishAll(); fake.now += day; t.refresh() }
        assertEquals(3, t.streak.value.current)
        fake.now += day // one full day without the goal
        t.refresh()
        assertEquals(0, t.streak.value.current)
        assertEquals(3, t.streak.value.best)
    }

    @Test
    fun `AC-TRE-22 reaching 3 days reports the milestone on the completion day`() {
        val fake = Fake(noon)
        val t = tracker(fake)
        repeat(3) { t.startWorkout(plan); t.finishAll(); if (it < 2) { fake.now += day; t.refresh() } }
        assertEquals(3, t.streak.value.milestoneOn(t.today()))
    }

    @Test
    fun `AC-TRE-22 a freeze earned on day 7 saves one missed day and is consumed`() {
        val fake = Fake(noon)
        val t = tracker(fake)
        repeat(7) { t.startWorkout(plan); t.finishAll(); fake.now += day; t.refresh() }
        assertEquals(1, t.streak.value.freezes)
        fake.now += day // day 8 passes without the goal
        t.refresh()
        assertEquals(7, t.streak.value.current)
        assertEquals(0, t.streak.value.freezes)
        t.startWorkout(plan); t.finishAll()
        assertEquals(8, t.streak.value.current)
    }

    @Test
    fun `AC-TRE-21 progress is saved with the rest and survives a restart, bad data falls back to empty`() {
        val fake = Fake(noon)
        val store = InMemoryKeyValueStore()
        tracker(fake, store).apply { startWorkout(plan); finishAll() }
        val reopened = tracker(fake, store)
        assertEquals(1, reopened.streak.value.current)
        assertTrue(assertNotNull(reopened.workout.value).completed)
        val broken = InMemoryKeyValueStore().also { it.putString("engagement_streak", "{nope"); it.putString("engagement_workout", "[") }
        val fresh = tracker(fake, broken)
        assertEquals(0, fresh.streak.value.current)
        assertNull(fresh.workout.value)
    }
}
