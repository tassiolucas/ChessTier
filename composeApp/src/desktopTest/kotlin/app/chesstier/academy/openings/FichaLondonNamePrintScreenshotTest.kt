package app.chesstier.academy.openings

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image

/** AC-VOZ-20 (#789): print do topo da ficha da abertura, com o nome "Sistema London" na tela. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class FichaLondonNamePrintScreenshotTest {
    @Test fun `AC-VOZ-20 a ficha do Londres mostra Sistema London`() {
        val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))
        val f = book.fichas.first { it.id == "london" }
        val replay = assertNotNull(PlayFromHere.replay(f))
        runSkikoComposeUiTest(size = androidx.compose.ui.geometry.Size(360f, 3600f), density = Density(1f, 1f)) {
            mainClock.autoAdvance = false
            setContent { ChessTierTheme(night = false) { PaperBackground { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) } } }
            repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(50) }
            onNodeWithText("Sistema London", substring = true).assertExists()
            val full = onRoot().captureToImage().asSkiaBitmap()
            val crop = Bitmap().also { check(full.extractSubset(it, IRect.makeXYWH(0, 0, 360, 800))) }
            val bytes = Image.makeFromBitmap(crop).encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
            val dir = File("../docs/design/789-sistema-london").apply { mkdirs() }
            File(dir, "ficha-london.png").writeBytes(bytes.bytes)
            assertTrue(bytes.bytes.size > 2_000)
        }
    }
}
