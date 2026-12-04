package app.chesstier.badge

import androidx.compose.ui.graphics.Color
import app.chesstier.ui.badge.earnedBadge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class EarnedBadgeTest {
    @Test fun earnedInsigniaUsesTheRealArtWhenItExists() {
        assertNotNull(earnedBadge("sarah", Color.Black).art)
    }

    /** #583: o caranguejo-arqueiro do Raffi aparece como insígnia ganha. */
    @Test fun raffiEarnedInsigniaUsesItsRealArt() {
        assertNotNull(earnedBadge("raffi", Color.Black).art)
    }

    @Test fun earnedInsigniaWithoutArtKeepsThePlaceholderColour() {
        val badge = earnedBadge("carol", Color.Red)
        assertNull(badge.art)
        assertEquals(Color.Red, badge.darkSquare)
    }
}
