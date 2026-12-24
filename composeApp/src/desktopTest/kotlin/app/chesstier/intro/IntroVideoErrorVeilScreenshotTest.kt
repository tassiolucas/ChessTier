package app.chesstier.intro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.chesstier.lessons.IntroVideoPlayback
import app.chesstier.runScreenTest
import app.chesstier.ui.INTRO_VIDEO_VEIL_TAG
import app.chesstier.ui.Status
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-VID-11 (#994): with no network the error text sits on a dark veil, not on the last colourful frame. */
@OptIn(ExperimentalTestApi::class)
class IntroVideoErrorVeilScreenshotTest {
    @Test fun ac_vid_11_error_text_has_a_dark_veil_over_a_bright_frame() = runScreenTest {
        setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFFFFD54F)), contentAlignment = Alignment.Center) {
                Status(IntroVideoPlayback().failed())
            }
        }
        waitForIdle()
        val bmp = onRoot().captureToImage().asSkiaBitmap()
        File("build/screenshots").apply { mkdirs() }.resolve("ac-vid-11-error-veil.png")
            .writeBytes(org.jetbrains.skia.Image.makeFromBitmap(bmp).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        onNodeWithText("Não foi possível abrir o vídeo agora.").assertExists()
        onNodeWithTag(INTRO_VIDEO_VEIL_TAG).assertExists()
        val argb = bmp.getColor(4, 4) // a corner: only the frame and the veil are there
        val luminance = (((argb shr 16) and 0xFF) * 0.299 + ((argb shr 8) and 0xFF) * 0.587 + (argb and 0xFF) * 0.114)
        assertTrue(luminance < 80, "the frame still shows through bright: luminance $luminance")
    }
}
