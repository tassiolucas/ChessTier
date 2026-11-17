package app.chesstier.intro

import app.chesstier.resources.Res
import app.chesstier.resources.sarah_full_body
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
}
