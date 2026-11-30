package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.openings.book.BookNote
import app.chesstier.openings.book.BookTrail
import app.chesstier.openings.book.LineKind
import app.chesstier.openings.book.Recognition
import app.chesstier.ui.match.OpeningStrip
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #522 prints: the opening strip (recognised line, left the studied line, out of book); day/night. */
class OpeningStripScreenshotTest {
    private val out = File("../docs/design/522-book-ui").apply { mkdirs() }

    @Test
    fun stripInDayAndNight() {
        val main = Recognition("D02", "Sistema Londres", "londres", LineKind.MAIN)
        val variant = Recognition("D02", "Variante do Bispo Cedo", "londres", LineKind.VARIATION)
        for (night in listOf(false, true)) {
            val scene = ImageComposeScene(720, 520, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) {
                    PaperBackground {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OpeningStrip(BookTrail(main, null))
                            OpeningStrip(BookTrail(variant, BookNote.LeftStudiedLine(variant.name)))
                            OpeningStrip(BookTrail(variant, BookNote.OutOfBook))
                        }
                    }
                }
            }
            for (frame in 0..5) scene.render(frame * 60_000_000L).close()
            val image = scene.render(6 * 60_000_000L)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            File(out, "strip-${if (night) "night" else "day"}.png").writeBytes(bytes)
            assertTrue(bytes.size > 2_000)
            image.close()
            scene.close()
        }
    }
}
