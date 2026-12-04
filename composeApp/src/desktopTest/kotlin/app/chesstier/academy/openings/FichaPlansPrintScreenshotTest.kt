package app.chesstier.academy.openings

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.gate.LayoutChecks
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image

/**
 * AC-ACA-19: prints da ficha (caixas PLANO DAS BRANCAS e PLANO DAS PRETAS) em retrato 360x800, paisagem 800x360 e fonte 1,3,
 * e o texto novo não pode ser cortado nem estourar a caixa. Prints recortados nas caixas vão para build/screenshots/aca-19.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class FichaPlansPrintScreenshotTest {
    private val out = File("build/screenshots/aca-19").apply { mkdirs() }
    private val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))
    private data class Vp(val slug: String, val w: Int, val h: Int, val font: Float)
    private val viewports = listOf(Vp("retrato", 360, 800, 1f), Vp("paisagem", 800, 360, 1f), Vp("retrato-fonte13", 360, 800, 1.3f), Vp("paisagem-fonte13", 800, 360, 1.3f))

    /** Renders the ficha on a tall surface (the real screen scrolls) and returns the texts cut by the layout check. */
    private fun shoot(f: Ficha, vp: Vp, save: Boolean): List<String> {
        val replay = assertNotNull(PlayFromHere.replay(f))
        var problems = emptyList<String>()
        runSkikoComposeUiTest(size = androidx.compose.ui.geometry.Size(vp.w.toFloat(), 3600f), density = Density(1f, vp.font)) {
            mainClock.autoAdvance = false
            setContent { ChessTierTheme(night = false) { PaperBackground { FichaContent(f, replay, onTrain = {}, onPlayHere = {}) } } }
            repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(50) }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val nodes = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            // Só o texto dos planos é desta entrega; outros trechos da ficha têm os seus próprios portões.
            val plans = (f.whitePlans + f.blackPlans + f.structure + f.traps.map { it.idea } + listOfNotNull(f.noTrapsNote)).map { it.take(25) }
            problems = LayoutChecks.cutTexts(nodes, root, false).filter { p -> plans.any { p.contains(it) } }
            if (save) {
                val top = onNodeWithText("PLANO DAS BRANCAS").fetchSemanticsNode().boundsInRoot.top.toInt() - 24
                val bottom = onNodeWithText("ESTRUTURA").fetchSemanticsNode().boundsInRoot.top.toInt() - 8
                val full = onRoot().captureToImage().asSkiaBitmap()
                val crop = Bitmap().also { bmp -> check(full.extractSubset(bmp, IRect.makeXYWH(0, top, vp.w, bottom - top))) }
                val bytes = Image.makeFromBitmap(crop).encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
                File(out, "ficha-${f.id}-${vp.slug}.png").writeBytes(bytes.bytes)
                // #809: ESTRUTURA e ARMADILHAS (ou a nota de ficha sem armadilha), do título da estrutura ao fim do último texto.
                val tail = (f.traps.map { it.idea } + listOfNotNull(f.noTrapsNote)).map { it.take(20) }
                val tailBottom = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
                    .filter { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { t -> tail.any { it in t.text } } == true }
                    .maxOf { it.boundsInRoot.bottom.toInt() } + 12
                val sTop = onNodeWithText("ESTRUTURA").fetchSemanticsNode().boundsInRoot.top.toInt() - 8
                val crop2 = Bitmap().also { bmp -> check(full.extractSubset(bmp, IRect.makeXYWH(0, sTop, vp.w, tailBottom - sTop))) }
                val bytes2 = Image.makeFromBitmap(crop2).encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
                File(out, "ficha-${f.id}-estrutura-armadilhas-${vp.slug}.png").writeBytes(bytes2.bytes)
            }
        }
        return problems
    }

    @Test fun `AC-ACA-19 prints dos planos em retrato, paisagem e fonte 1_3`() {
        for (id in listOf("london", "siciliana-najdorf", "gambito-dama-recusado", "nimzo-india", "italiana")) {
            val f = book.fichas.first { it.id == id }
            for (vp in viewports) assertEquals(emptyList(), shoot(f, vp, save = true), "$id ${vp.slug}")
        }
    }

    /** #809: as fichas de estrutura e armadilha mais longas também não cortam texto. */
    @Test fun `AC-ACA-19 estrutura e armadilhas mais longas nao cortam texto em nenhum tamanho`() {
        val longest = book.fichas.sortedByDescending { f -> f.structure.length + f.traps.sumOf { it.idea.length } + (f.noTrapsNote?.length ?: 0) }.take(6)
        for (f in longest) for (vp in viewports) assertEquals(emptyList(), shoot(f, vp, save = false), "${f.id} ${vp.slug}")
    }

    @Test fun `AC-ACA-19 as fichas de plano mais longo nao cortam texto em nenhum tamanho`() {
        val longest = book.fichas.sortedByDescending { f -> (f.whitePlans + f.blackPlans).sumOf { it.length } }.take(6)
        for (f in longest) for (vp in viewports) assertEquals(emptyList(), shoot(f, vp, save = false), "${f.id} ${vp.slug}")
    }
}
