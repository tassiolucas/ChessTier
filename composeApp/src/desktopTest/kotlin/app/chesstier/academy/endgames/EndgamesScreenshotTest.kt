package app.chesstier.academy.endgames

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.endgames.EndgamesScreen
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders 6f (list of endings) in day and night (build/screenshots) for review. */
class EndgamesScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean): ByteArray {
        val density = 2f
        val scene = ImageComposeScene(width = (392 * density).toInt(), height = (1300 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { EndgamesScreen(done = setOf("krk"), onOpen = {}, onPlay = {}) } }
        }
        var image = scene.render(0)
        for (frame in 1..10) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun endgamesInDayAndNight() {
        val day = shoot("academy-endgames-day", night = false)
        val night = shoot("academy-endgames-night", night = true)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }
}
