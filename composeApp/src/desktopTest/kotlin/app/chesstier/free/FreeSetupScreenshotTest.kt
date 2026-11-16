package app.chesstier.free

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeMatchColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupContent
import app.chesstier.ui.PaperBackground
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Board 5f, day and night: editable Elo with shortcuts and the Blitz category with its rhythms (#308). */
class FreeSetupScreenshotTest {
    private fun shoot(night: Boolean, name: String) {
        val density = 2.5f
        val scene = ImageComposeScene((412 * density).toInt(), (800 * density).toInt(), Density(density)) {
            ChessTierTheme(night) {
                PaperBackground {
                    FreeSetupContent(
                        EngineKind.STOCKFISH, "1500", true, FreeMatchColor.RANDOM, FreeClockCategory.BLITZ, FreeClockCategory.BLITZ.rhythms[1],
                        CommonBoardSet.CLASSICO, {}, {}, {}, {}, {}, {}, {}, {}, {},
                    )
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..10) { Thread.sleep(30); image.close(); image = scene.render(frame * 30_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty")).bytes
        File("build/screenshots").apply { mkdirs() }.resolve(name).writeBytes(bytes)
        image.close()
        assertTrue(bytes.size > 10_000)
    }

    @Test fun day() = shoot(false, "free-setup-5f-day.png")

    @Test fun night() = shoot(true, "free-setup-5f-night.png")
}
