package app.chesstier.academy.openings

import app.chesstier.academy.AcademyLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EcoGuideTest {
    @Test fun volumesAreAThroughE() = assertEquals(listOf("A", "B", "C", "D", "E"), EcoGuide.letters)

    @Test fun rangeCoversTheWholeVolume() {
        assertEquals("A00–A99", EcoGuide.range("A"))
        assertEquals("E00–E99", EcoGuide.range("E"))
    }

    @Test fun levelBandsMatchTheRatingThatPlacesYouInThem() {
        AcademyLevel.entries.forEach { lvl ->
            val (lo, hi) = lvl.ratingBand
            assertEquals(lvl, AcademyLevel.forRating(lo), "low end of $lvl")
            if (hi != null) assertEquals(lvl, AcademyLevel.forRating(hi), "high end of $lvl")
        }
        assertNull(AcademyLevel.N4.ratingBand.second)
        assertEquals(1000 to 1499, AcademyLevel.N2.ratingBand.let { it.first to it.second })
    }
}
