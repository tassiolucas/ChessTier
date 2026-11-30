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
import app.chesstier.ui.badge.TutorBoardsContent
import app.chesstier.ui.badge.TutorVideosContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Boards 8a (grid: earned, in play, locked, future collections) and 8b (Sarah's insignia detail), day and night. */
class CollectiblesScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val docs = File("../docs/design/collectibles").apply { mkdirs() }
    private val docs532 = File("../docs/design/532").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean, w: Int = 392, h: Int = 846, fontScale: Float = 1f, content: @Composable () -> Unit) {
        val scene = ImageComposeScene((w * density).toInt(), (h * density).toInt(), Density(density, fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        var image = scene.render(0)
        for (f in 1..10) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name.png").writeBytes(bytes)
        File(docs, "$name.png").writeBytes(bytes)
        if (name.startsWith("532-")) File(docs532, "$name.png").writeBytes(bytes)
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

    @Test fun tutorBoardsInDayAndNight() {
        val journey = JourneyProgress(
            listOf(FloorProgress.Won, FloorProgress.Won) + List(Roster.FLOORS - 2) { FloorProgress.Locked },
            emptyMap(),
        )
        val entries = tutorBoardEntries(journey, "sarah")
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            shoot("8a-collectibles-boards-$tag", night, h = 1580) { TutorBoardsContent(entries, onUse = {}, onBack = {}) }
            shoot("8a-collectibles-boards-small-$tag", night, w = 360, h = 640) { TutorBoardsContent(entries, onUse = {}, onBack = {}) }
            shoot("8a-collectibles-boards-font13-$tag", night, w = 360, h = 640, fontScale = 1.3f) { TutorBoardsContent(entries, onUse = {}, onBack = {}) }
            // Tall enough to show the whole grid down to the "Tabuleiros dos tutores · 2 DE 12 ›" card.
            shoot("8a-entry-$tag", night, h = 1900) { CollectiblesScreen(journey) }
            shoot("8a-entry-small-$tag", night, w = 360, h = 2100) { CollectiblesScreen(journey) }
            shoot("8a-entry-font13-$tag", night, w = 360, h = 2500, fontScale = 1.3f) { CollectiblesScreen(journey) }
        }
    }

    // AC-TAB-07 / #532: Vídeos screen and its entry card in Coleções, day and night, portrait, small and font 1,3.
    @Test fun tutorVideosInDayAndNight() {
        val journey = JourneyProgress(
            listOf(FloorProgress.Won) + List(Roster.FLOORS - 1) { FloorProgress.Locked },
            emptyMap(),
        )
        val entries = tutorVideoEntries(journey, seen = setOf("sarah"))
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            shoot("532-videos-$tag", night, h = 1500) { TutorVideosContent(entries, onPlay = {}, onBack = {}) }
            shoot("532-videos-small-$tag", night, w = 360, h = 1500) { TutorVideosContent(entries, onPlay = {}, onBack = {}) }
            shoot("532-videos-font13-$tag", night, w = 360, h = 1700, fontScale = 1.3f) { TutorVideosContent(entries, onPlay = {}, onBack = {}) }
            shoot("532-entry-$tag", night, h = 2000) { CollectiblesScreen(journey, videosUnlocked = 1) }
            shoot("532-entry-font13-$tag", night, w = 360, h = 2700, fontScale = 1.3f) { CollectiblesScreen(journey, videosUnlocked = 1) }
        }
    }
}
