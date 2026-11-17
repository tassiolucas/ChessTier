package app.chesstier.academy.middlegame

import app.chesstier.academy.EloSpan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every Middlegame lesson is shown by Elo band, not N1-N4 (#412). */
class MiddlegameBandsTest {
    private fun lesson(id: String) = MiddlegameCatalog.lessons.first { it.id == id }

    @Test fun aLessonWithoutTopicUsesItsSectionLevels() {
        assertEquals(EloSpan(0, 1600), lesson("fund-open-file").eloSpan) // Fundamentals N1..N2
        assertEquals(EloSpan(1600, 2000), lesson("calc-staged").eloSpan) // PlanningCalculation N3
    }

    @Test fun aPawnStructureLessonUsesItsTopicLevels() {
        assertEquals(EloSpan(2000, 3000), MiddlegameCatalog.lessons.first { it.topic == PawnStructureTopic.Hedgehog }.eloSpan)
        assertEquals(EloSpan(1000, 2000), MiddlegameCatalog.lessons.first { it.topic == PawnStructureTopic.FrenchChain }.eloSpan)
    }

    @Test fun everyLessonHasANonEmptySpanInsideTheTower() {
        for (l in MiddlegameCatalog.lessons) assertTrue(l.eloSpan.min < l.eloSpan.max && l.eloSpan.min >= 0 && l.eloSpan.max <= 3000, l.id)
    }
}
