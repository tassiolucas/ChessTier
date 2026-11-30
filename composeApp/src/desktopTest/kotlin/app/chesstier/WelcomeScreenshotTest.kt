package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.WelcomeRoute
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** First-run welcome (#346) in day and night. Prints go to build/screenshots. */
class WelcomeScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean): ByteArray {
        val preference = BoardPreference(InMemoryKeyValueStore())
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { WelcomeRoute(preference, onDone = {}) } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun welcomeRendersInDayAndNight() {
        val day = shoot("welcome-day", night = false)
        val night = shoot("welcome-night", night = true)
        assertTrue(day.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }
}
