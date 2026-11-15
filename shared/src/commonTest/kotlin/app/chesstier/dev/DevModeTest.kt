package app.chesstier.dev

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevModeTest {
    private val trail = TutorLessons.SARAH
    private val still = Triple(0f, 0f, 9.81f)
    private val hard = Triple(0f, 0f, 40f)

    private fun feed(d: ShakeDetector, vararg samples: Pair<Long, Triple<Float, Float, Float>>): List<Boolean> =
        samples.map { (t, v) -> d.onSample(t, v.first, v.second, v.third) }

    @Test fun threeHardShakesInsideTheWindowTrigger() {
        val result = feed(ShakeDetector(), 0L to hard, 200L to still, 300L to hard, 500L to still, 600L to hard)
        assertEquals(listOf(false, false, false, false, true), result)
    }

    @Test fun gentleMovementNeverTriggers() {
        val d = ShakeDetector()
        val gentle = Triple(0f, 0f, 12f)
        assertFalse((0L..5_000L step 150).any { d.onSample(it, gentle.first, gentle.second, gentle.third) })
    }

    @Test fun slowShakesOutsideTheWindowDoNotTrigger() {
        val result = feed(ShakeDetector(), 0L to hard, 600L to hard, 1_200L to hard, 1_800L to hard)
        assertFalse(result.any { it })
    }

    @Test fun oneSustainedJoltIsOneShake() {
        val result = feed(ShakeDetector(), 0L to hard, 20L to hard, 40L to hard, 60L to hard)
        assertFalse(result.any { it })
    }

    @Test fun cooldownSwallowsAnImmediateSecondGesture() {
        val d = ShakeDetector()
        feed(d, 0L to hard, 200L to hard, 400L to hard)
        val again = feed(d, 600L to hard, 800L to hard, 1_000L to hard)
        assertFalse(again.any { it })
        val later = feed(d, 5_000L to hard, 5_200L to hard, 5_400L to hard)
        assertTrue(later.last())
    }

    @Test fun releasedWithDevModeOpensEveryStopBossAndFloor() {
        val real = LessonProgress(completed = 2)
        val t = real.released(devMode = true)
        assertTrue(trail.lessons.all { t.stateOf(trail, it.number) == LessonState.DONE })
        assertTrue(t.examUnlocked(trail))
        val j = JourneyProgress().released(devMode = true)
        assertTrue(j.floors.none { it == FloorProgress.Locked })
        assertEquals(Roster.FLOORS, j.floors.size)
    }

    @Test fun releasedWithoutDevModeIsTheRealProgressUntouched() {
        val trailReal = LessonProgress(completed = 2)
        val journeyReal = JourneyProgress()
        assertEquals(trailReal, trailReal.released(devMode = false))
        assertEquals(journeyReal, journeyReal.released(devMode = false))
        assertEquals(LessonState.LOCKED, trailReal.released(false).stateOf(trail, 9))
        assertTrue(journeyReal.released(false).floors.any { it == FloorProgress.Locked })
    }
}
