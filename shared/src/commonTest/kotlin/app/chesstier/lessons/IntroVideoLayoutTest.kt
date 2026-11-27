package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IntroVideoLayoutTest {
    @Test
    fun portraitVideoOnTallerScreenFillsWidthWithoutBand() {
        // 9:16 video on a 9:20 screen (#638): the old fit left a black band on the right.
        val size = coverSize(1080, 2400, 720f, 1280f)
        assertEquals(1350, size.width) // 2400 * 9/16
        assertEquals(2400, size.height)
    }

    @Test
    fun landscapeVideoOnPortraitScreenScalesByHeight() {
        val size = coverSize(1080, 1920, 1920f, 1080f)
        assertEquals(1920, size.height)
        assertTrue(size.width >= 1080)
    }

    @Test
    fun unknownVideoSizeFallsBackToTheContainer() {
        assertEquals(CoverSize(1080, 2400), coverSize(1080, 2400, 0f, 0f))
    }
}
