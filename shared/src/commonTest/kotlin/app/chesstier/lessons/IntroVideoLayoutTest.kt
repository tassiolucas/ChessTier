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

    @Test
    fun realIntroOnTheEmulatorScreenKeepsTheAspectAndCoversBothAxes() {
        // v1/sarah/intro.mp4 is 480x848 with no baked bars; the emulator screen is 1080x2400.
        val s = coverScale(1080, 2400, 480f, 848f)
        assertEquals(1f, s.y, 0.001f)
        assertEquals(1.2574f, s.x, 0.001f)
        // stretched into the box and scaled, the picture has the video's own aspect and covers the box
        assertEquals(480f / 848f, (1080 * s.x) / (2400 * s.y), 0.002f)
        assertTrue(s.x >= 1f && s.y >= 1f)
    }

    @Test
    fun scaleIsNeverBelowOneOnAnyScreen() {
        for ((w, h) in listOf(1080 to 2400, 720 to 1280, 1200 to 1920, 2400 to 1080)) {
            val s = coverScale(w, h, 480f, 848f)
            assertTrue(s.x >= 1f && s.y >= 1f, "$w x $h")
            assertEquals(480f / 848f, (w * s.x) / (h * s.y), 0.002f)
        }
        assertEquals(CoverScale(1f, 1f), coverScale(1080, 2400, 0f, 0f))
    }
}
