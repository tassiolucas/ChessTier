package app.chesstier.navigation

import app.chesstier.insight.Concept
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FreePlayReviewKeyTest {
    @Test
    fun reviewKeysRoundTripForOneThemeAndForAll() {
        listOf(Destination.FreePlayReview(), Destination.FreePlayReview(Concept.FORK)).forEach {
            assertEquals(it, Destination.fromKey(it.key))
        }
    }

    @Test
    fun unknownThemeInSavedStateIsDropped() {
        assertNull(Destination.fromKey("free-play-review:NOT_A_CONCEPT"))
    }
}
