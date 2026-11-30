package app.chesstier.academy.openings

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import org.jetbrains.skia.EncodedImageFormat

/** Ficha 6d with the per-move intent dialogue and a picked variant. Prints go to build/screenshots. */
class FichaIntentScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))

    private fun shoot(name: String, f: Ficha, ply: Int): ByteArray {
        val replay = assertNotNull(PlayFromHere.replay(f))
        val scene = ImageComposeScene((392 * 2.5f).toInt(), (2000 * 2.5f).toInt(), Density(2.5f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) { PaperBackground { FichaContent(f, replay, onTrain = {}, onPlayHere = {}, initialPly = ply) } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun dialogueAppearsOnceAMoveIsPlayed() {
        val f = book.fichas.first { it.id == "italiana" }
        assertFalse(shoot("ficha-intent-start", f, 0).contentEquals(shoot("ficha-intent-ply4", f, 4)))
    }
}
