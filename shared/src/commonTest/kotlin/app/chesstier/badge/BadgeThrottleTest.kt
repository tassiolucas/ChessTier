package app.chesstier.badge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BadgeThrottleTest {
    @Test
    fun onlyOpeningRoutineIsThrottledTacticsAreNot() {
        assertTrue(ConceptCatalog.isRoutine(app.chesstier.insight.Concept.CONTROLS_CENTER))
        assertTrue(ConceptCatalog.isRoutine(app.chesstier.insight.Concept.DEVELOPS_MINOR))
        assertFalse(ConceptCatalog.isRoutine(app.chesstier.insight.Concept.CAPTURES_HANGING))
        assertFalse(ConceptCatalog.isRoutine(app.chesstier.insight.Concept.FORK))
    }

    @Test
    fun firstTimeAlwaysPassesAndDoesNotConsumeTheCommonSlot() {
        val t = BadgeThrottle(minPlyGap = 6)
        assertTrue(t.allow(ply = 1, firstTime = true))
        assertTrue(t.allow(ply = 3, firstTime = true))
        assertTrue(t.allow(ply = 5, firstTime = false)) // first common seal of the game
    }

    @Test
    fun commonSealsNeedTheGapSinceTheLastCommonSeal() {
        val t = BadgeThrottle(minPlyGap = 6)
        assertTrue(t.allow(ply = 1, firstTime = false))
        assertFalse(t.allow(ply = 3, firstTime = false))
        assertFalse(t.allow(ply = 5, firstTime = false))
        assertTrue(t.allow(ply = 7, firstTime = false))
    }

    @Test
    fun aNewGameResetsTheGap() {
        val t = BadgeThrottle(minPlyGap = 6)
        assertTrue(t.allow(ply = 21, firstTime = false))
        assertTrue(t.allow(ply = 1, firstTime = false))
    }

    @Test
    fun resetClearsTheGapEvenForAnEqualOrHigherPly() {
        val t = BadgeThrottle(minPlyGap = 6)
        assertTrue(t.allow(ply = 5, firstTime = false))
        t.reset()
        assertTrue(t.allow(ply = 5, firstTime = false))
        t.reset()
        assertTrue(t.allow(ply = 9, firstTime = false))
    }
}
