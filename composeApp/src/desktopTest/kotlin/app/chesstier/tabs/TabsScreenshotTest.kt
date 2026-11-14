package app.chesstier.tabs

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.ui.BadgesTab
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.TrainingsTab
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import org.jetbrains.skia.EncodedImageFormat

/** Provisional Treinos and Insígnias tabs (#173), day and night; PNGs go to build/screenshots. */
class TabsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val journey = JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Training(2)) + List(10) { FloorProgress.Locked })

    private fun shoot(name: String, night: Boolean, content: @androidx.compose.runtime.Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        var image = scene.render(0)
        for (frame in 1..20) {
            Thread.sleep(40)
            image.close()
            image = scene.render(frame * 40_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun `trainings tab renders in day and night`() {
        val day = shoot("trainings-tab-day", night = false) { TrainingsTab(journey) {} }
        val night = shoot("trainings-tab-night", night = true) { TrainingsTab(journey) {} }
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun `badges tab renders in day and night`() {
        val day = shoot("badges-tab-day", night = false) { BadgesTab(journey) }
        val night = shoot("badges-tab-night", night = true) { BadgesTab(journey) }
        assertFalse(day.contentEquals(night))
    }
}
