package app.chesstier.academy.openings

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Boards 6c (list) and 6d (ficha) in day and night. Prints go to build/screenshots. */
class OpeningsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))

    private fun shoot(name: String, night: Boolean, height: Int = 1500, content: @androidx.compose.runtime.Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (height * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun listRendersInDayAndNight() {
        val day = shoot("openings-6c-day", false) { OpeningsListContent(book, onOpen = {}, initiallyOpen = "BC") }
        val night = shoot("openings-6c-night", true) { OpeningsListContent(book, onOpen = {}, initiallyOpen = "BC") }
        assertTrue(day.isNotEmpty()); assertFalse(day.contentEquals(night))
    }

    @Test fun ecoHelpExplanationChangesTheListInDayAndNight() {
        listOf(false, true).forEach { night ->
            val tag = if (night) "night" else "day"
            val closed = shoot("openings-eco-closed-$tag", night) { OpeningsListContent(book, onOpen = {}, initiallyOpen = "B") }
            val opened = shoot("openings-eco-help-$tag", night) { OpeningsListContent(book, onOpen = {}, initiallyOpen = "B", initiallyHelpOpen = true) }
            assertFalse(closed.contentEquals(opened), "ECO explanation must show up in the list ($tag)")
        }
    }

    @Test fun fichaRendersInDayAndNight() {
        val f = book.fichas.first { it.id == "italiana" }
        val replay = assertNotNull(PlayFromHere.replay(f))
        val day = shoot("openings-6d-day", false, 1700) { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) }
        val night = shoot("openings-6d-night", true, 1700) { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) }
        assertTrue(day.isNotEmpty()); assertFalse(day.contentEquals(night))
    }
}
