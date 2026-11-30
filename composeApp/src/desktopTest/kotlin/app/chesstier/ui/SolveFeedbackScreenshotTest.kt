package app.chesstier.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.game.PlayerColor
import app.chesstier.ui.kit.DsButton
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import org.jetbrains.skia.EncodedImageFormat

/** #478 prints: solved square (tint + ✓), bubble while celebrating, then the DS button; day/night, 360×640, font 1× and 1.3×. */
class SolveFeedbackScreenshotTest {
    private val out = File("../docs/design/478-solve-feedback").apply { mkdirs() }
    private val placement = "1K1N4/1PP1N1P1/P6P/8/3p4/2b5/2q5/1k2Q3"

    private fun shoot(name: String, night: Boolean, scale: Float, phase: SolvePhase, reduce: Boolean = false): ByteArray {
        val scene = ImageComposeScene(720, 1280, Density(2f, scale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalReduceMotion provides reduce) {
                    PaperBackground {
                        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                            Text("Como andam torre, bispo e dama", style = ChessTier.type.action, color = ChessTier.colors.ink)
                            ChessBoardView(placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth(), solvedSquare = "e1")
                            Text(if (phase == SolvePhase.CELEBRATING) "✓ Isso!" else "Isso! Posição resolvida.", color = ChessTier.colors.ink)
                            if (phase == SolvePhase.READY) DsButton("Próxima posição", {}, Modifier.fillMaxWidth(), primary = true)
                        }
                    }
                }
            }
        }
        for (frame in 0..12) scene.render(frame * 60_000_000L).close()
        val image = scene.render(13 * 60_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        image.close()
        scene.close()
        return bytes
    }

    @Test
    fun celebratingThenReadyInDayAndNight() {
        for (night in listOf(false, true)) for (scale in listOf(1f, 1.3f)) {
            val tag = "${if (night) "night" else "day"}-${if (scale == 1f) "1x" else "1.3x"}"
            val a = shoot("celebrating-$tag", night, scale, SolvePhase.CELEBRATING)
            val b = shoot("ready-$tag", night, scale, SolvePhase.READY)
            assertFalse(a.contentEquals(b), "button must appear after the pause ($tag)")
        }
        shoot("celebrating-reduced-day-1x", false, 1f, SolvePhase.CELEBRATING, reduce = true)
    }
}
