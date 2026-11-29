package app.chesstier.intro

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.intro.HERO_TAG
import app.chesstier.ui.intro.InteractionScreen
import java.io.File
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * AC-VID-05 (PR #525, QA reprovou a paisagem): na Tela das Interações em paisagem o busto da Sarah mostra o rosto inteiro
 * (do topo da cabeça ao queixo), em dia/noite e fonte 1,0/1,3. Medido com a tela útil do emulador em paisagem, 866×363 dp.
 * Prints em `build/screenshots/interacoes-paisagem/`.
 */
@OptIn(ExperimentalTestApi::class)
class InteractionLandscapeScreenshotTest {
    private val out = File("build/screenshots/interacoes-paisagem").apply { mkdirs() }
    private val dpr = 2.625f
    // sarah_bust_hd.webp is 720×787 px; in the art the chin sits at ~45% of the height, so 55% shows head-top to chin with margin
    private val artW = 720f
    private val artH = 787f
    private val faceFraction = 0.55f

    private fun visibleFraction(widthPx: Float, heightPx: Float): Float {
        val scale = max(widthPx / artW, heightPx / artH) // ContentScale.Crop, anchored at the top
        return (heightPx / scale / artH).coerceAtMost(1f)
    }

    @Test
    fun `AC-VID-05 landscape bust shows the whole face day and night at both font scales`() {
        val problems = mutableListOf<String>()
        for (night in listOf(false, true)) for (font in listOf(1f, 1.3f)) {
            runSkikoComposeUiTest(size = Size(866 * dpr, 363 * dpr), density = Density(dpr, font)) {
                mainClock.autoAdvance = false
                setContent {
                    ChessTierTheme(night = night) {
                        PaperBackground {
                            InteractionScreen(checkNotNull(Roster.byId("sarah")), IntroTimeline().stateAt(4000), false, {})
                        }
                    }
                }
                repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(60) }
                val size = onNodeWithTag(HERO_TAG).fetchSemanticsNode().size
                val shown = visibleFraction(size.width.toFloat(), size.height.toFloat())
                val tag = "${if (night) "noite" else "dia"}-fonte$font"
                File(out, "interacoes-paisagem-$tag.png").writeBytes(
                    (Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes,
                )
                if (shown < faceFraction) problems += "$tag: hero ${size.width / dpr}x${size.height / dpr} dp shows only ${(shown * 100).toInt()}% of the bust"
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }
}
