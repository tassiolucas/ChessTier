package app.chesstier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.board.MockChessnutBoard
import app.chesstier.ui.CardPanel
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.HeavyDownloadSetting
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.LocalButtonTextAudit
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-REL-11: prints das Opções com "Baixar conteúdo pesado" em retrato (360x800), paisagem (800x360) e fonte 1,3, sem texto estourando o botão. */
class HeavyDownloadSettingScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, widthDp: Int, heightDp: Int, fontScale: Float): List<TextLayoutResult> {
        val layouts = mutableListOf<TextLayoutResult>()
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        val density = 2.5f
        val scene = ImageComposeScene((widthDp * density).toInt(), (heightDp * density).toInt(), Density(density, fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) {
                PaperBackground {
                    Box(Modifier.padding(24.dp)) {
                        CompositionLocalProvider(LocalButtonTextAudit provides { layouts += it }) {
                            Box(Modifier.width((widthDp - 48).dp)) { CardPanel("Opções") { HeavyDownloadSetting(facade) } }
                        }
                    }
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..10) { image.close(); image = scene.render(frame * 50_000_000L) }
        File(out, "heavy-download-$name.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
        image.close(); scene.close()
        return layouts
    }

    @Test
    fun optionShowsInPortraitLandscapeAndLargeFont() {
        for ((name, w, h, f) in listOf(Shot("retrato", 360, 800, 1f), Shot("paisagem", 800, 360, 1f), Shot("fonte-1_3", 360, 800, 1.3f))) {
            val layouts = shoot(name, w, h, f)
            assertTrue(layouts.size >= 2, "$name: both choices are drawn")
            assertTrue(layouts.none { it.didOverflowWidth }, "$name: a label overflows its button")
            assertTrue(File(out, "heavy-download-$name.png").length() > 0)
        }
    }

    private data class Shot(val name: String, val w: Int, val h: Int, val font: Float)
}
