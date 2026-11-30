package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.progress.KnowledgeProgressContent
import app.chesstier.ui.progress.ProgressTexts
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-AUL-33: print da tela "Meu progresso" com as 4 trilhas (roda no regressivo; o print vai em docs/design/60-progresso). */
class KnowledgeProgressScreenshotTest {
    private val out = File("build/progress").apply { mkdirs() }

    private val book = KnowledgeBook(
        progress = mapOf(
            "desenvolvimento" to KnowledgeProgress("desenvolvimento", KnowledgeState.MASTERED, gamesUsed = 3),
            "roque" to KnowledgeProgress("roque", KnowledgeState.MASTERED, gamesUsed = 3),
            "tempo" to KnowledgeProgress("tempo", KnowledgeState.PRACTICING, gamesUsed = 1),
            "pecas-soltas" to KnowledgeProgress("pecas-soltas", KnowledgeState.MASTERED, gamesUsed = 3),
            "xeque-e-mate" to KnowledgeProgress("xeque-e-mate", KnowledgeState.PRACTICING, gamesUsed = 2),
            "garfo" to KnowledgeProgress("garfo", KnowledgeState.PRESENTED),
            "coluna-aberta" to KnowledgeProgress("coluna-aberta", KnowledgeState.PRACTICING, gamesUsed = 1),
            "rei-ativo" to KnowledgeProgress("rei-ativo", KnowledgeState.PRESENTED),
        ),
    )

    @Test fun fourTracks_ACAUL33() {
        for (night in listOf(false, true)) {
            val scene = ImageComposeScene(420, 2250, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) { PaperBackground { KnowledgeProgressContent(book) } }
            }
            val png = scene.render(0L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            assertTrue(png.size > 10_000, "print vazio")
            File(out, "progresso-${if (night) "night" else "day"}.png").writeBytes(png)
        }
        assertTrue(ProgressTexts.EXERCISE_ONLY.isNotBlank())
    }
}
