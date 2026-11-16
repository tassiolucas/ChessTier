package app.chesstier.badge

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.badge.CollectibleDetail
import app.chesstier.ui.badge.CollectiblesScreen
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Boards 8a (grid: earned, in play, locked, future collections) and 8b (Sarah's insignia detail), day and night. */
class CollectiblesScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val docs = File("../docs/design/collectibles").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean, content: @Composable () -> Unit) {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        var image = scene.render(0)
        for (f in 1..10) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name.png").writeBytes(bytes)
        File(docs, "$name.png").writeBytes(bytes)
    }

    @Test fun gridAndDetailInDayAndNight() {
        val journey = JourneyProgress(
            listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(Roster.FLOORS - 2) { FloorProgress.Locked },
            mapOf("sarah" to app.chesstier.journey.Conquest("2026-11-16T10:00:00Z", 1180)),
        )
        val sarah = collectibles(journey).first { it.opponentId == "sarah" }
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            shoot("8a-collectibles-$tag", night) { CollectiblesScreen(journey) }
            shoot("8b-collectible-detail-$tag", night) { CollectibleDetail(sarah, 12, onBack = {}, modifier = androidx.compose.ui.Modifier) }
        }
    }
}
