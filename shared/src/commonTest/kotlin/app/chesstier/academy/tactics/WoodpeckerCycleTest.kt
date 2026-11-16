package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WoodpeckerCycleTest {
    @Test fun startsAtCycleOneWithNoTarget() {
        val fresh = WoodpeckerProgress()
        assertEquals(1, fresh.nextCycle)
        assertNull(fresh.targetSeconds)
    }

    @Test fun finishingACycleRecordsItsTimeAndUnlocksTheNext() {
        val after = WoodpeckerProgress().record(CycleRun(number = 1, seconds = 600, solved = 12, total = 12))
        assertEquals(listOf(600), after.runs.map { it.seconds })
        assertEquals(2, after.nextCycle)
    }

    @Test fun nextTargetIsEightyPercentOfTheLastTime() {
        val after = WoodpeckerProgress().record(CycleRun(1, 600, 12, 12))
        assertEquals(480, after.targetSeconds)
    }

    @Test fun anUnfinishedOrRepeatedCycleDoesNotUnlockAnything() {
        val one = WoodpeckerProgress().record(CycleRun(1, 600, 12, 12))
        assertEquals(one, one.record(CycleRun(2, 300, 9, 12)))
        assertEquals(one, one.record(CycleRun(1, 500, 12, 12)))
    }
}
