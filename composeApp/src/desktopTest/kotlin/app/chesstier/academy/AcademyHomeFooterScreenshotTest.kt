package app.chesstier.academy

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AreaFooter
import kotlin.test.Test
import kotlin.test.assertTrue
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextLayoutResult

/** "Faixa recomendada" and the counter must never overlap (#412 QA), at narrow and common widths, day and night. */
class AcademyHomeFooterScreenshotTest {
    private fun bounds(widthDp: Int, night: Boolean, recommended: String, status: String): Pair<Rect, Rect> {
        var result = Rect.Zero to Rect.Zero
        val scene = ImageComposeScene(width = widthDp * 2, height = 400, density = Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { Box(Modifier.width(widthDp.dp)) { AreaFooter(recommended, status) { a, b -> result = a to b } } }
            }
        }
        var image = scene.render(0)
        for (f in 1..5) { Thread.sleep(30); image.close(); image = scene.render(f * 30_000_000L) }
        image.close(); scene.close()
        return result
    }

    @Test fun recommendedBandNeverOverlapsTheCounter() {
        for (width in listOf(320, 360, 412)) for (night in listOf(false, true)) {
            val (a, b) = bounds(width, night, "Faixa recomendada: ??? · 1200–1400", "3 de 47 fichas")
            assertTrue(a.width > 0 && b.width > 0, "both texts measured at $width dp")
            assertTrue(a.right <= b.left, "overlap at $width dp night=$night: $a vs $b")
        }
    }

    /** The band range ("0–400") never splits across lines, at any width where the text must wrap (Meio de jogo card). */
    @Test fun bandRangeStaysOnOneLine() {
        for (widthDp in 120..300 step 5) {
            var broken: String? = null
            val scene = ImageComposeScene(width = 400, height = 400, density = Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = false) {
                    val label = tutorBandLabel(TutorBands.all.first())
                    assertTrue(label.contains("0\u2060–\u2060400"), "dash must be glued to both numbers: $label")
                    val text = "Faixa recomendada: $label"
                    Box(Modifier.width(widthDp.dp)) {
                        BasicText(text, onTextLayout = { r: TextLayoutResult ->
                            val range = text.indexOf("0\u2060–")
                            if (r.getLineForOffset(range) != r.getLineForOffset(text.length - 1)) broken = "width=$widthDp: $text"
                        })
                    }
                }
            }
            scene.render(0).close(); scene.close()
            assertTrue(broken == null, "band range wrapped at $broken")
        }
    }
}
