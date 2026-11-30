package app.chesstier.academy

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import app.chesstier.ui.academy.AcademyWelcomeSheet
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders the Academia home and its welcome sheet (#481) in day/night, 360×640, normal and 1.3× font (build/screenshots). */
class AcademyWelcomeScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean, sheet: Boolean, fontScale: Float): ByteArray {
        val kv = InMemoryKeyValueStore()
        val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
        val ui = if (sheet) AcademyWelcome(kv).onEntry() else AcademyWelcomeUi()
        val density = 2f
        val scene = ImageComposeScene(width = (360 * density).toInt(), height = (640 * density).toInt(), density = Density(density, fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, welcome = ui) } }
        }
        var image = scene.render(0)
        for (frame in 1..5) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    /** Sheet over the Academia, with the middle scrolled to its very end (the part QA could not see in #503). */
    private fun shootScrolledToEnd(name: String, night: Boolean, fontScale: Float): ByteArray {
        val kv = InMemoryKeyValueStore()
        val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
        val ui = AcademyWelcome(kv).onEntry()
        val scroll = ScrollState(0)
        val density = 2f
        val scene = ImageComposeScene(width = (360 * density).toInt(), height = (640 * density).toInt(), density = Density(density, fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { Box { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}); AcademyWelcomeSheet(ui, {}, {}, scroll) } }
            }
        }
        var image = scene.render(0)
        for (frame in 1..2) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        assertTrue(scroll.maxValue > 0, "the sheet must overflow at 360x640 (font $fontScale)")
        runBlocking { scroll.scrollTo(scroll.maxValue) }
        for (frame in 3..6) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        assertTrue(scroll.value == scroll.maxValue)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun welcomeSheetScrolledToEndInDayAndNight() {
        val shots = listOf(false, true).flatMap { night ->
            val t = if (night) "night" else "day"
            listOf(shootScrolledToEnd("academy-welcome-sheet-end-$t", night, 1f), shootScrolledToEnd("academy-welcome-sheet-end-font13-$t", night, 1.3f))
        }
        assertTrue(shots.all { it.isNotEmpty() })
    }

    @Test fun welcomeSheetAndHelpButtonRenderInDayAndNight() {
        val shots = listOf(false, true).flatMap { night ->
            val t = if (night) "night" else "day"
            listOf(
                shoot("academy-welcome-home-$t", night, sheet = false, fontScale = 1f),
                shoot("academy-welcome-sheet-$t", night, sheet = true, fontScale = 1f),
                shoot("academy-welcome-sheet-font13-$t", night, sheet = true, fontScale = 1.3f),
            )
        }
        assertTrue(shots.all { it.isNotEmpty() })
        assertTrue(!shots[0].contentEquals(shots[1]) && !shots[0].contentEquals(shots[3]))
    }
}
