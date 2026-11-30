package app.chesstier.academy.tactics

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.tactics.TacticsHubContent
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** 6e Táticas in day and night (build/screenshots), at the design's 392x1297 frame. */
class TacticsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean, group: TacticsGroup): ByteArray {
        val scene = ImageComposeScene(width = 392 * 2, height = 1297 * 2, density = Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    TacticsHubContent(
                        rating = 1180, group = group, cycleLabel = "Ciclo 2 · meta: 8:00",
                        solvedByTheme = mapOf("fork" to 3, "pin" to 1, "hangingPiece" to 12),
                        onGroup = {}, onDaily = {}, onTheme = {}, onCycle = {},
                    )
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..8) {
            Thread.sleep(50)
            image.close()
            image = scene.render(frame * 50_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun hubInDayAndNight() {
        val day = shoot("academy-tactics-6e-day", night = false, group = TacticsGroup.MOTIVES)
        val night = shoot("academy-tactics-6e-night", night = true, group = TacticsGroup.MOTIVES)
        assertTrue(day.isNotEmpty() && night.isNotEmpty() && !day.contentEquals(night))
    }

    @Test fun groupsLookDifferent() {
        val motives = shoot("academy-tactics-6e-motives", false, TacticsGroup.MOTIVES)
        val mates = shoot("academy-tactics-6e-mates", false, TacticsGroup.MATES)
        assertTrue(!motives.contentEquals(mates))
    }
}
