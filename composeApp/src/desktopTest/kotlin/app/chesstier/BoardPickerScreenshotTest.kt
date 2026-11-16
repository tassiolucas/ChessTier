package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.CommonBoardSet
import app.chesstier.ui.BoardPickerScreen
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Board 2k in day and night. Prints go to build/screenshots. */
class BoardPickerScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { BoardPickerScreen(CommonBoardSet.CLASSICO, onUse = {}) } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun pickerRendersInDayAndNight() {
        val day = shoot("board-picker-day", night = false)
        val night = shoot("board-picker-night", night = true)
        assertTrue(day.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }
}
