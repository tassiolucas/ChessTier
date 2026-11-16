package app.chesstier.academy.openings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpacedRepetitionTest {
    private fun run(vararg grades: Grade): List<ReviewState> {
        var s = SpacedRepetition.first(today = 100)
        var day = 100L
        return grades.map { g -> s = SpacedRepetition.review(s, g, day); day = s.dueDay; s }
    }

    @Test fun firstPassComesBackTomorrowThenInSixDays() {
        val (a, b) = run(Grade.PASS, Grade.PASS)
        assertEquals(1, a.intervalDays); assertEquals(101, a.dueDay)
        assertEquals(6, b.intervalDays); assertEquals(107, b.dueDay)
    }

    @Test fun intervalsKeepGrowingOnEveryPass() {
        val gaps = run(Grade.PASS, Grade.PASS, Grade.PASS, Grade.PASS, Grade.PASS).map { it.intervalDays }
        assertTrue(gaps.zipWithNext().all { (x, y) -> y > x }, "gaps $gaps")
        assertEquals(17, gaps[2]) // SM-2: ease rises 0.1 per clean pass, then 6 * 2.8 = 16.8 rounds to 17
    }

    @Test fun aFailureResetsToTomorrowAndLowersEase() {
        val s = run(Grade.PASS, Grade.PASS, Grade.PASS, Grade.FAIL).last()
        assertEquals(0, s.repetitions)
        assertEquals(1, s.intervalDays)
        assertTrue(s.ease < SpacedRepetition.START_EASE + 0.2)
    }

    @Test fun easeNeverDropsBelowTheFloor() =
        assertEquals(SpacedRepetition.MIN_EASE, run(*Array(12) { Grade.FAIL }).last().ease)

    @Test fun afterAResetIntervalsGrowAgainFromOne() {
        val states = run(Grade.PASS, Grade.PASS, Grade.FAIL, Grade.PASS, Grade.PASS)
        assertEquals(listOf(1, 6, 1, 1, 6), states.map { it.intervalDays })
    }
}
