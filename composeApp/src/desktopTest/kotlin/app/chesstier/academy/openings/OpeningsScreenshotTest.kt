package app.chesstier.academy.openings

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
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
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class OpeningsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))

    private fun shoot(name: String, night: Boolean, height: Int = 1500, content: @androidx.compose.runtime.Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (height * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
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
            assertFalse(closed == opened, "ECO explanation must show up in the list ($tag)")
        }
    }

    @Test fun levelHelpChangesTheListInDayAndNight() {
        listOf(false, true).forEach { night ->
            val tag = if (night) "night" else "day"
            val closed = shoot("openings-levels-closed-$tag", night) { OpeningsListContent(book, onOpen = {}, initiallyOpen = "B") }
            val opened = shoot("openings-levels-help-$tag", night) { OpeningsListContent(book, onOpen = {}, initiallyOpen = "B", initiallyLevelHelpOpen = true) }
            assertFalse(closed.contentEquals(opened), "N1–N4 explanation must show up ($tag)")
        }
    }

    @Test fun tappingWhatIsThisShowsTheExplanationAndTappingAgainHidesIt() {
        val scene = ImageComposeScene((392 * density).toInt(), (1500 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) { PaperBackground { OpeningsListContent(book, onOpen = {}, initiallyOpen = "B") } }
        }
        try {
            var t = 0L
            fun frame(): ByteArray { t += 200; return scene.render(t * 16_000_000L).let { img -> (img.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also { img.close() } } } // 200 frames on: ripples are over
            fun tap() {
                val at = Offset(TAP_X * density, TAP_Y * density)
                scene.sendPointerEvent(PointerEventType.Press, at); scene.render(++t * 16_000_000L).close()
                scene.sendPointerEvent(PointerEventType.Release, at); scene.render(++t * 16_000_000L).close()
                scene.sendPointerEvent(PointerEventType.Exit, at); scene.render(++t * 16_000_000L).close()
            }
            // Compare below the help row only: the pressed link keeps a hover/ripple tint of its own.
            fun below(png: ByteArray): List<Int> {
                val bmp = org.jetbrains.skia.Bitmap.makeFromImage(org.jetbrains.skia.Image.makeFromEncoded(png))
                val from = (HELP_BOTTOM * density).toInt()
                return (from until bmp.height step 3).flatMap { y -> (0 until bmp.width step 3).map { x -> bmp.getColor(x, y) } }
            }
            val closed = below(frame())
            tap()
            val opened = below(frame())
            assertFalse(closed == opened, "tap on \"o que é isso?\" must show the explanation")
            tap()
            val again = below(frame())
            assertTrue(closed == again, "second tap must hide the explanation")
        } finally { scene.close() }
    }

    @Test fun fichaRendersInDayAndNight() {
        val f = book.fichas.first { it.id == "italiana" }
        val replay = assertNotNull(PlayFromHere.replay(f))
        val day = shoot("openings-6d-day", false, 1700) { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) }
        val night = shoot("openings-6d-night", true, 1700) { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) }
        assertTrue(day.isNotEmpty()); assertFalse(day.contentEquals(night))
    }

    @Test fun frenchFichaWithNotationChipsInDayAndNight() {
        val f = book.fichas.first { it.id == "francesa" }
        val replay = assertNotNull(PlayFromHere.replay(f))
        val day = shoot("openings-notation-francesa-day", false, 1700) { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) }
        val night = shoot("openings-notation-francesa-night", true, 1700) { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) }
        assertTrue(day.isNotEmpty()); assertFalse(day.contentEquals(night))
    }

    private companion object { const val TAP_X = 345f; const val TAP_Y = 93f; const val HELP_BOTTOM = 130f } // "o que é isso?", right of the help line
}
