package app.chesstier.academy

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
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
        val scene = ImageComposeScene(width = (360 * density).toInt(), height = (640 * density).toInt(), density = Density(density, fontScale)) {
            ChessTierTheme(night = night) { PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, welcome = ui) } }
        }
        var image = scene.render(0)
        for (frame in 1..5) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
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
