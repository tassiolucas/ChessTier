package app.chesstier.dev

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.dev.DevBanner
import app.chesstier.ui.dev.DevConfirm
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** "DEV MODE" band and the confirmation dialog, day and night. */
class DevModeScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean): ByteArray {
        val d = 2.5f
        val scene = ImageComposeScene((412 * d).toInt(), (820 * d).toInt(), Density(d), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { Box(Modifier.fillMaxSize()) { DevBanner({}); DevConfirm({}, {}) } }
            }
        }
        var image = scene.render(0)
        for (f in 1..10) { Thread.sleep(50); image = scene.render(f * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        scene.close()
        return bytes
    }

    @Test
    fun bannerAndDialogByDayAndNight() {
        val day = shoot("dev-mode-day", false)
        val night = shoot("dev-mode-night", true)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }
}
