package app.chesstier.intro

import app.chesstier.resources.Res
import app.chesstier.resources.sarah_full_body
import app.chesstier.resources.sarah_bust_hd
import app.chesstier.ui.intro.interactionPortrait
import app.chesstier.ui.intro.introArt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntroArtTest {
    @Test
    fun sarahPresentationUsesTheFullBodyPhoto() {
        assertEquals(Res.drawable.sarah_full_body, introArt("sarah"))
    }

    @Test
    fun tutorsWithoutArtKeepThePlaceholder() {
        assertNull(introArt("someone-else"))
    }

    @Test
    fun interactionScreenUsesTheHighResolutionBustForSarahOnly() {
        assertEquals(Res.drawable.sarah_bust_hd, interactionPortrait("sarah"))
        assertNull(interactionPortrait("someone-else"))
    }
}
