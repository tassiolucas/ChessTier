package app.chesstier.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeMatchColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.navigation.Destination
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * AC-LAY-01 (docs/aceite/layout.md), issue #749: in landscape 640×360 at font 1,3 the "Relógio" section of the free-match setup
 * (the screen and the "Jogo livre" tab body) must not be squeezed to a sliver by a pinned "Começar a partida" bar: the right
 * column scrolls as a whole, so its scroll area is the full height and the first clock buttons are whole without scrolling.
 * Prints go to `build/screenshots/free-setup-clock/`.
 */
@OptIn(ExperimentalTestApi::class)
class FreeSetupClockLandscapeTest {
    private val out = File("build/screenshots/free-setup-clock").apply { mkdirs() }
    private val dpr = 2f

    /** Status bar ~24 dp on top (the emulator showed ~19). Bottom system inset 0: in the #751 re-QA landscape run the tab bar was 61,5 dp, i.e. its own height with no gesture inset; the bar itself is real. */
    private val bars = WindowInsets(top = 24.dp, bottom = 0.dp)

    private fun SemanticsNode.unclipped() = Rect(positionInRoot, Size(size.width.toFloat(), size.height.toFloat()))

    private fun check(w: Int, h: Int, font: Float, category: FreeClockCategory?, withBar: Boolean = false): List<String> {
        val problems = mutableListOf<String>()
        runSkikoComposeUiTest(size = Size(w * dpr, h * dpr), density = Density(dpr, font)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground {
                        // withBar: the "Jogo livre" tab body exactly as App hosts it: ScreenInsetsFrame (status bar on top) above the real BottomBar
                        // (navigation bar below). Both insets are simulated, because on desktop the real ones are zero (#751 re-QA: the body is
                        // 360 - status - bar, not 360 - bar).
                        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
                            ScreenInsetsFrame(immersive = false, showsBottomBar = withBar, modifier = androidx.compose.ui.Modifier.weight(1f).fillMaxWidth(), insets = if (withBar) bars else WindowInsets(0)) {
                                FreeSetupContent(EngineKind.HUMAN_MAIA, 1100, FreeMatchColor.WHITE, category, category?.rhythms?.get(0), CommonBoardSet.CLASSICO, {}, {}, {}, {}, {}, {}, {}, {})
                            }
                            if (withBar) BottomBar(Destination.FreePlay, onSelect = {}, insets = bars)
                        }
                    }
                }
            }
            repeat(6) { mainClock.advanceTimeBy(250); Thread.sleep(50) }
            // The scroll area of the right column (the one that holds "Sem relógio"): it must use most of the screen height, not a sliver.
            val sem = onAllNodesWithText("Sem relógio").fetchSemanticsNodes().firstOrNull()
            val viewport = sem?.let { n -> generateSequence(n.parent) { it.parent }.firstOrNull { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }?.boundsInRoot }
            if (viewport == null) problems += "\"Sem relógio\" is not inside a scroll"
            else {
                if (!withBar && viewport.height < h * dpr * 0.95f) problems += "scroll area of the clock column is only ${viewport.height / dpr} dp of $h dp"
                for (label in if (withBar) listOf("Bullet", "Blitz", "Um pouco mais fácil") else listOf("Bullet", "Blitz")) {
                    val node = onAllNodesWithText(label).fetchSemanticsNodes().firstOrNull()
                    if (node == null) { problems += "\"$label\" not found"; continue }
                    val r = node.unclipped()
                    if (r.bottom > viewport.bottom + 1f || r.top < viewport.top - 1f) problems += "\"$label\" cut without scrolling: ${r.top / dpr}..${r.bottom / dpr} dp, viewport ${viewport.top / dpr}..${viewport.bottom / dpr} dp"
                }
            }
            val image = Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap())
            File(out, "relogio-${w}x$h-fonte$font-${category ?: "sem"}${if (withBar) "-aba" else ""}.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        return problems.map { "${w}x$h font $font ${category ?: "no clock"}${if (withBar) " tab" else ""}: $it" }
    }

    @Test
    fun `AC-LAY-01 landscape 640x360 font 1,3 clock buttons are whole and the column is not squeezed`() {
        val problems = listOf<FreeClockCategory?>(null, FreeClockCategory.RAPID).flatMap { check(640, 360, 1.3f, it) }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `AC-LAY-01 landscape 640x360 font 1,0 clock buttons are whole`() {
        val problems = listOf<FreeClockCategory?>(null, FreeClockCategory.RAPID).flatMap { check(640, 360, 1f, it) }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `AC-LAY-01 landscape 640x360 tab body above the navigation bar shows Bullet and Blitz whole without scrolling`() {
        val problems = listOf(1f, 1.3f).flatMap { f -> listOf<FreeClockCategory?>(null, FreeClockCategory.RAPID).flatMap { check(640, 360, f, it, withBar = true) } }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }
}
