package app.chesstier.match

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.LocalButtonTextAudit
import app.chesstier.ui.match.ThreatAskRow
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #62: "O que ele ameaça?" and the "Nada" answer, day and night, at 360 and 412 dp, always on one line. */
class ThreatAskRowScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, widthDp: Int, night: Boolean, asking: Boolean): List<TextLayoutResult> {
        val layouts = mutableListOf<TextLayoutResult>()
        val density = 2.5f
        val scene = ImageComposeScene((widthDp * density).toInt(), (120 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalButtonTextAudit provides { layouts += it }) {
                    PaperBackground { Box(Modifier.fillMaxWidth()) { ThreatAskRow(asking, {}, {}) } }
                }
            }
        }
        for (f in 0..6) scene.render(f * 50_000_000L).close()
        val image = scene.render(400_000_000L)
        File(out, "$name.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
        image.close()
        scene.close()
        return layouts.toList()
    }

    @Test
    fun labelsStayOnOneLine() {
        for (w in listOf(360, 412)) for (night in listOf(false, true)) for (asking in listOf(false, true)) {
            val layouts = shoot("threat-ask-${if (night) "night" else "day"}-${if (asking) "asking" else "idle"}-$w", w, night, asking)
            assertTrue(layouts.isNotEmpty(), "no button rendered")
            assertEquals(emptyList(), layouts.filter { it.lineCount > 1 || it.didOverflowWidth }.map { it.layoutInput.text.text })
        }
    }
}
