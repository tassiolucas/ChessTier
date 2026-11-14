package app.chesstier.puzzle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReviewSchedulerTest {
    private val day = 86_400_000L
    private val t0 = 20_000 * day + 5_000 // some time inside a UTC day

    @Test fun cleanFirstTryLeavesNothingToReview() {
        val s = ReviewScheduler().record("a", clean = true, nowMs = t0)
        assertTrue(s.entries.isEmpty())
        assertTrue(s.due(t0 + 30 * day).isEmpty())
    }

    @Test fun mistakeReturnsInOneDayNotBefore() {
        val s = ReviewScheduler().record("a", clean = false, nowMs = t0)
        assertTrue(s.due(t0).isEmpty())
        assertEquals(listOf("a"), s.due(t0 + day))
    }

    @Test fun cleanReviewsWalkOneThreeSevenThenLeave() {
        var s = ReviewScheduler().record("a", false, t0)
        var now = t0 + day
        s = s.record("a", true, now)
        assertTrue(s.due(now + 3 * day - 1).isEmpty())
        assertEquals(listOf("a"), s.due(now + 3 * day))
        now += 3 * day
        s = s.record("a", true, now)
        assertTrue(s.due(now + 7 * day - 1).isEmpty())
        assertEquals(listOf("a"), s.due(now + 7 * day))
        now += 7 * day
        s = s.record("a", true, now)
        assertTrue(s.entries.isEmpty())
    }

    @Test fun mistakeInReviewRestartsAtOneDay() {
        var s = ReviewScheduler().record("a", false, t0)
        s = s.record("a", true, t0 + day)            // now waiting 3 days
        s = s.record("a", false, t0 + 4 * day)       // fails the review
        assertEquals(listOf("a"), s.due(t0 + 5 * day))
        assertTrue(s.due(t0 + 5 * day - day / 2 - 6_000).isEmpty())
    }

    @Test fun dueListsOnlyDueOldestFirst() {
        val s = ReviewScheduler().record("late", false, t0 + day).record("early", false, t0)
        assertEquals(listOf("early"), s.due(t0 + day))
        assertEquals(listOf("early", "late"), s.due(t0 + 2 * day))
    }
}
