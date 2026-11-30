package app.chesstier

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.chesstier.journey.EloChange
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.EloCelebration
import app.chesstier.ui.kit.LocalButtonTextAudit
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #560: the Elo celebration is a centred dialog; the text never takes 3 lines at 360x640, also at 1.3x font and in landscape. */
class EloCelebrationScreenshotTest {
    private val out = File("build/screenshots/elo-dialogo").apply { mkdirs() }

    private data class Shape(val name: String, val wDp: Int, val hDp: Int, val fontScale: Float)

    private val shapes = listOf(
        Shape("360x640", 360, 640, 1f),
        Shape("360x640-fonte-1_3x", 360, 640, 1.3f),
        Shape("640x360-paisagem", 640, 360, 1f),
        Shape("640x360-paisagem-fonte-1_3x", 640, 360, 1.3f),
    )

    private fun shoot(shape: Shape, night: Boolean, change: EloChange, tag: String): List<TextLayoutResult> {
        val layouts = mutableListOf<TextLayoutResult>()
        val density = 2f
        val scene = ImageComposeScene((shape.wDp * density).toInt(), (shape.hDp * density).toInt(), Density(density, shape.fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalReduceMotion provides true, LocalButtonTextAudit provides { layouts += it }) {
                    PaperBackground { EloCelebration(change, onContinue = {}) }
                }
            }
        }
        repeat(10) { scene.render(it * 16_000_000L).close() }
        val image = scene.render(1_000_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$tag-${shape.name}-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
        return layouts
    }

    @Test
    fun textStaysOnOneOrTwoLinesInEveryShapeDayAndNight() {
        val failures = buildList {
            for (shape in shapes) for (night in listOf(false, true)) {
                val layouts = shoot(shape, night, EloChange(100, 120, false), "elo")
                assertTrue(layouts.isNotEmpty(), "no text measured")
                layouts.filter { it.lineCount > 2 || it.didOverflowWidth }
                    .forEach { add("${shape.name} night=$night: '${it.layoutInput.text.text}' ${it.lineCount} lines overflow=${it.didOverflowWidth}") }
                // The gain and the new Elo are each one line; the new Elo reads "Agora você tem 120."
                val texts = layouts.associateBy { it.layoutInput.text.text }
                assertEquals(1, texts["+20"]?.lineCount, "gain wraps at ${shape.name}")
                assertEquals(1, texts["Agora você tem 120."]?.lineCount, "new Elo wraps at ${shape.name}")
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun ceilingNoteFitsToo() {
        for (shape in shapes) for (night in listOf(false, true)) {
            val layouts = shoot(shape, night, EloChange(180, 200, true), "elo-teto")
            val bad = layouts.filter { it.lineCount > 2 || it.didOverflowWidth }
                .joinToString { "'${it.layoutInput.text.text}' ${it.lineCount} lines overflow=${it.didOverflowWidth}" }
            assertTrue(bad.isEmpty(), "ceiling note too long at ${shape.name} night=$night: $bad")
        }
    }
}
