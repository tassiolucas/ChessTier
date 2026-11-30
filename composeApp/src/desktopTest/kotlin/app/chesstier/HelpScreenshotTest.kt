package app.chesstier

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.HelpScreen
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.ScreenInsetsFrame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * AC-LAY-15 (#695): "Ajuda e documentação" in portrait (360x800) and landscape (800x360), font 1,0 and 1,3, day and night,
 * at the top and after scrolling to the end. Prints go to build/screenshots/ajuda-*.png; the scroll must move the content.
 */
class HelpScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, widthDp: Int, heightDp: Int, font: Float, night: Boolean): Pair<ByteArray, ByteArray> {
        val bars = WindowInsets(top = 24.dp, bottom = 48.dp)
        val scene = ImageComposeScene(widthDp * 2, heightDp * 2, Density(2f, fontScale = font), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { ScreenInsetsFrame(false, false, insets = bars) { HelpScreen(onBack = {}) } } }
        }
        try {
            for (f in 0..10) scene.render(f * 40_000_000L).close()
            val top = scene.render(500_000_000L).let { val b = it.png(); it.close(); b }
            File(out, "$name.png").writeBytes(top)
            repeat(60) { i ->
                scene.sendPointerEvent(PointerEventType.Scroll, Offset(widthDp.toFloat(), heightDp.toFloat()), scrollDelta = Offset(0f, 8f))
                scene.render((600 + i) * 1_000_000L).close()
            }
            val end = scene.render(900_000_000L).let { val b = it.png(); it.close(); b }
            File(out, "$name-fim.png").writeBytes(end)
            return top to end
        } finally {
            scene.close()
        }
    }

    private fun org.jetbrains.skia.Image.png() = (encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes

    @Test
    fun `AC-LAY-15 help prints in portrait and landscape, font 1_0 and 1_3, day and night`() {
        for (night in listOf(false, true)) for ((orient, w, h) in listOf(Triple("retrato", 360, 800), Triple("paisagem", 800, 360))) for (font in listOf(1.0f, 1.3f)) {
            val name = "ajuda-$orient${if (font > 1f) "-fonte13" else ""}-${if (night) "noite" else "dia"}"
            val (top, end) = shoot(name, w, h, font, night)
            assertTrue(!top.contentEquals(end), "$name: scrolling did not move the content")
        }
    }
}
