package app.chesstier.engagement

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ofensiva de dias seguidos: AC-TRE-21 (soma, perda), AC-TRE-22 (marcos, congelar). Dias são dias locais (época). */
class StreakTest {
    private fun days(from: Long, count: Int, start: Streak = Streak()): Streak =
        (0 until count).fold(start) { s, i -> s.recordGoalMet(from + i) }

    @Test
    fun `AC-TRE-21 each consecutive day with the goal adds one`() {
        val s = days(100, 3)
        assertEquals(3, s.current)
        assertEquals(3, s.best)
        assertTrue(s.doneOn(102))
        assertFalse(s.doneOn(103))
    }

    @Test
    fun `AC-TRE-20 the goal twice in the same day counts once`() {
        val once = Streak().recordGoalMet(100)
        assertEquals(once, once.recordGoalMet(100))
        assertEquals(1, once.recordGoalMet(100).current)
    }

    @Test
    fun `AC-TRE-21 a missed day without freeze loses the streak and keeps the best`() {
        val s = days(100, 5)
        assertEquals(5, s.shown(105)) // today still open: nothing lost yet
        assertEquals(0, s.shown(107)) // 105 and 106 passed without the goal
        val back = s.recordGoalMet(107)
        assertEquals(1, back.current)
        assertEquals(5, back.best)
    }

    @Test
    fun `AC-TRE-21 the next day keeps the streak alive until the day ends`() {
        val s = days(100, 4)
        assertEquals(4, s.shown(104))
        assertEquals(5, s.recordGoalMet(104).current)
    }

    @Test
    fun `AC-TRE-22 a freeze is earned at every 7 consecutive days and capped at 2`() {
        assertEquals(0, days(100, 6).freezes)
        assertEquals(1, days(100, 7).freezes)
        assertEquals(2, days(100, 14).freezes)
        assertEquals(2, days(100, 21).freezes)
    }

    @Test
    fun `AC-TRE-22 milestones 3 7 30 and 100 are reported on the day they are reached only`() {
        val seen = mutableListOf<Int>()
        var s = Streak()
        for (d in 0 until 100) {
            s = s.recordGoalMet(1000L + d)
            s.milestoneOn(1000L + d)?.let { seen += it }
            assertNull(s.milestoneOn(1000L + d + 1))
        }
        assertEquals(listOf(3, 7, 30, 100), seen)
    }

    @Test
    fun `AC-TRE-22 a freeze forgives one missed day and is consumed`() {
        val s = days(100, 7) // 1 freeze, last day 106
        val forgiven = s.sync(108) // 107 missed
        assertEquals(7, forgiven.current)
        assertEquals(0, forgiven.freezes)
        val next = s.recordGoalMet(108)
        assertEquals(8, next.current) // the frozen day does not add, today does
        assertEquals(0, next.freezes)
    }

    @Test
    fun `AC-TRE-22 sync is idempotent so reopening the app does not spend a second freeze`() {
        val s = days(100, 14) // 2 freezes
        assertEquals(s.sync(115), s.sync(115).sync(115)) // last day 113: only 114 was missed
        assertEquals(1, s.sync(115).freezes)
    }

    @Test
    fun `AC-TRE-22 two missed days need two freezes`() {
        val s = days(100, 14) // 2 freezes, last day 113
        val kept = s.sync(116) // 114 and 115 missed
        assertEquals(14, kept.current)
        assertEquals(0, kept.freezes)
    }

    @Test
    fun `AC-TRE-22 missing more days than freezes loses the streak and spends none`() {
        val s = days(100, 7) // 1 freeze
        val lost = s.sync(110) // 107..109 missed, 3 days
        assertEquals(0, lost.current)
        assertEquals(1, lost.freezes)
        assertEquals(7, lost.best)
    }

    @Test
    fun `AC-TRE-21 a clock that goes back does not change the streak`() {
        val s = days(100, 3)
        assertEquals(s, s.recordGoalMet(99))
        assertEquals(s, s.sync(99))
    }

    @Test
    fun `AC-TRE-22 the day a freeze is earned is known so the completion screen can say it`() {
        assertFalse(days(100, 6).freezeEarnedOn(105))
        assertTrue(days(100, 7).freezeEarnedOn(106))
        assertFalse(days(100, 7).freezeEarnedOn(107))
        assertTrue(days(100, 14).freezeEarnedOn(113))
    }
}
