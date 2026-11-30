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

/** Board 5f, day and night: the Elo slider (#544) with the level shortcuts and the Blitz category with its rhythms (#308). */
class FreeSetupScreenshotTest {
    private fun shoot(night: Boolean, name: String, widthDp: Int = 412, heightDp: Int = 800, fontScale: Float = 1f) {
        val density = 2.5f
        val scene = ImageComposeScene((widthDp * density).toInt(), (heightDp * density).toInt(), Density(density, fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night) {
                PaperBackground {
                    FreeSetupContent(
                        EngineKind.STOCKFISH, 1500, FreeMatchColor.RANDOM, FreeClockCategory.BLITZ, FreeClockCategory.BLITZ.rhythms[1],
                        CommonBoardSet.CLASSICO, {}, {}, {}, {}, {}, {}, {}, {},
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

    @Test fun smallPhoneDay() = shoot(false, "free-setup-544-360-day.png", 360, 640)

    @Test fun smallPhoneNight() = shoot(true, "free-setup-544-360-night.png", 360, 640)

    @Test fun largeFontDay() = shoot(false, "free-setup-544-font13-day.png", 360, 640, 1.3f)

    @Test fun largeFontNight() = shoot(true, "free-setup-544-font13-night.png", 360, 640, 1.3f)
}
