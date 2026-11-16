package app.chesstier.academy

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders 6b in day and night (build/screenshots) for review. */
class AcademyHomeScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private class Fake(override val id: AcademyAreaId, val p: AcademyProgress) : AcademyArea { override fun progress() = p; override fun accepts(itemId: String) = true }

    private fun shoot(name: String, night: Boolean): ByteArray {
        val store = AcademyStore(app.chesstier.data.InMemoryKeyValueStore())
        store.record(AcademyResume("openings", "italian", "Italiana · Treinar a linha", "Aberturas · lance 4 de 9"))
        val catalog = AcademyCatalog(listOf(Fake(AcademyAreaId.OPENINGS, AcademyProgress(3, 44)), Fake(AcademyAreaId.TACTICS, AcademyProgress(18, 70))))
        val state = catalog.home(1200, store)
        val density = 2f
        val scene = ImageComposeScene(width = (392 * density).toInt(), height = (760 * density).toInt(), density = Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}) } }
        }
        var image = scene.render(0)
        for (frame in 1..10) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun academyHomeInDayAndNight() {
        val day = shoot("academy-home-day", night = false)
        val night = shoot("academy-home-night", night = true)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }
}
