package app.chesstier.journey

import app.chesstier.game.TimeControl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EloRulesTest {
    private val fresh = JourneyProgress()
    private val floor2 = JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(10) { FloorProgress.Locked })

    private fun min(m: Long, inc: Long = 0) = TimeControl(m * 60_000, inc * 1_000)

    @Test fun playerStartsAtZero() = assertEquals(0, EloRules.START)

    @Test fun ceilingIsTheCurrentTutorsTopUntilTheBossFalls() {
        assertEquals(400, EloRules.ceiling(fresh))
        assertEquals(800, EloRules.ceiling(floor2))
        assertEquals(400, EloRules.bandFloor(floor2))
    }

    @Test fun clockClassesFollowTheEstimatedDuration() {
        assertEquals(ClockClass.NONE, ClockClass.of(null))
        assertEquals(ClockClass.BULLET, ClockClass.of(min(1)))
        assertEquals(ClockClass.BULLET, ClockClass.of(min(2, 1)))
        assertEquals(ClockClass.BLITZ, ClockClass.of(min(3)))
        assertEquals(ClockClass.BLITZ, ClockClass.of(min(5)))
        assertEquals(ClockClass.RAPID, ClockClass.of(min(10)))
        assertEquals(ClockClass.RAPID, ClockClass.of(min(15, 10)))
        assertEquals(ClockClass.CLASSIC, ClockClass.of(min(30)))
        assertEquals(ClockClass.CLASSIC, ClockClass.of(min(90, 30)))
    }

    @Test fun academyNeverTakesEloAndGivesAFixedGain() {
        assertEquals(8, EloRules.afterAcademy(0, fresh))
        assertEquals(400, EloRules.afterAcademy(397, fresh)) // stops at the ceiling
        assertEquals(400, EloRules.afterAcademy(400, fresh))
    }

    @Test fun lessonsGiveALittleAndTakeALittleNeverBelowTheBand() {
        assertEquals(10, EloRules.afterLesson(0, true, fresh))
        assertEquals(98, EloRules.afterLesson(100, false, fresh))
        assertEquals(0, EloRules.afterLesson(1, false, fresh))
        assertEquals(400, EloRules.afterLesson(400, false, floor2)) // band floor of floor 2
    }

    @Test fun gameAgainstEqualBotWinGivesHalfK() {
        assertEquals(116, EloRules.afterGame(100, 100, 1.0, null, fresh))
        assertEquals(84, EloRules.afterGame(100, 100, 0.0, null, fresh))
        assertEquals(100, EloRules.afterGame(100, 100, 0.5, null, fresh))
    }

    @Test fun fasterClocksPayMoreOnWinsOnly() {
        assertEquals(100 + 18, EloRules.afterGame(100, 100, 1.0, min(30), fresh)) // 16 * 1.10 = 17.6
        assertEquals(100 + 20, EloRules.afterGame(100, 100, 1.0, min(10), fresh)) // 16 * 1.25
        assertEquals(100 + 24, EloRules.afterGame(100, 100, 1.0, min(5), fresh)) // 16 * 1.5
        assertEquals(100 + 32, EloRules.afterGame(100, 100, 1.0, min(1), fresh)) // 16 * 2
        assertEquals(84, EloRules.afterGame(100, 100, 0.0, min(1), fresh)) // losses carry no bonus
    }

    @Test fun harderBotPaysMoreAndLosingToItCostsLess() {
        val winHard = EloRules.afterGame(100, 300, 1.0, null, fresh) - 100
        val winEqual = EloRules.afterGame(100, 100, 1.0, null, fresh) - 100
        val lossHard = 100 - EloRules.afterGame(100, 300, 0.0, null, fresh)
        assertTrue(winHard > winEqual)
        assertTrue(lossHard < 16)
    }

    @Test fun gamesNeverPassTheCeilingNorFallBelowTheBand() {
        assertEquals(400, EloRules.afterGame(395, 1500, 1.0, min(1), fresh))
        assertEquals(400, EloRules.afterGame(405, 100, 0.0, null, floor2))
        assertEquals(0, EloRules.afterGame(3, 3000, 0.0, null, fresh))
    }

    @Test fun clampPullsOldSavesIntoTheBand() {
        assertEquals(400, EloRules.clamp(1200, fresh))
        assertEquals(400, EloRules.clamp(100, floor2))
    }

    @Test fun meterFillsFromBandFloorToCeiling() {
        val half = EloRules.meter(600, floor2)
        assertEquals(EloMeter(600, 400, 800), half)
        assertEquals(0.5f, half.fraction)
        assertEquals(0f, EloRules.meter(0, fresh).fraction)
        assertTrue(EloRules.meter(400, fresh).full)
    }
}
