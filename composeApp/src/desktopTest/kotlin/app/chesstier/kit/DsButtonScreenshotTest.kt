package app.chesstier.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.DsButton
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #479 prints: the former orange buttons ("Próxima posição", "Continuar", "Começar"...) are now the primary blue-ink button. 360×640, font 1.0× and 1.3×. */
class DsButtonScreenshotTest {
    private val out = File("../docs/design/479-ds-button").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean, fontScale: Float) {
        val density = 2f
        val scene = ImageComposeScene(360 * 2, 640 * 2, Density(density, fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Como andam torre, bispo e dama", style = ChessTier.type.action, color = ChessTier.colors.ink)
                        Text("Isso! Posição resolvida.", color = ChessTier.colors.ink)
                        DsButton("Próxima posição", {}, Modifier.fillMaxWidth(), primary = true)
                        DsButton("Dica", {}, Modifier.fillMaxWidth())
                        DsButton("Continuar", {}, Modifier.fillMaxWidth(), primary = true)
                        DsButton("Próximo lance", {}, Modifier.fillMaxWidth(), primary = true)
                        DsButton("Fechar", {}, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        assertTrue(bytes.isNotEmpty())
        image.close()
        scene.close()
    }

    @Test
    fun dayAndNightAtBothFontScales() {
        for (night in listOf(false, true)) for (scale in listOf(1.0f, 1.3f)) {
            shoot("next-position-${if (night) "night" else "day"}-${if (scale == 1.0f) "1x" else "1.3x"}", night, scale)
        }
    }
}
