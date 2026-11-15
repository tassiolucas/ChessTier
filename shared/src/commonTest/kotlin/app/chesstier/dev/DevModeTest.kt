package app.chesstier.dev

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.trail.Trail
import app.chesstier.trail.TrailProgress
import app.chesstier.trail.StopState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DevModeTest {
    private val trail = Trail.SARAH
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

    @Test fun completedUpToMarksStopsDoneAndOpensTheNextOne() {
        val p = TrailProgress().completedUpTo(trail, 7)
        assertEquals(StopState.DONE, p.stateOf(trail, 7))
        assertEquals(StopState.CURRENT, p.stateOf(trail, 8))
        assertEquals(StopState.LOCKED, p.stateOf(trail, 9))
        assertFalse(p.bossUnlocked(trail))
    }

    @Test fun completedUpToTheLastStopOpensTheBoss() {
        assertTrue(TrailProgress().completedUpTo(trail, trail.stops.size).bossUnlocked(trail))
    }

    @Test fun completedUpToClampsAndNeverGoesBackward() {
        assertTrue(TrailProgress().completedUpTo(trail, 99).bossUnlocked(trail))
        assertEquals(5, TrailProgress(completed = 5).completedUpTo(trail, 3).completed)
        assertEquals(0, TrailProgress().completedUpTo(trail, -2).completed)
    }

    @Test fun allUnlockedOpensEveryFloor() {
        val j = JourneyProgress().allUnlocked()
        assertTrue(j.floors.none { it == FloorProgress.Locked })
        assertEquals(Roster.FLOORS, j.floors.size)
        assertNotEquals(JourneyProgress(), j)
    }
}
