package app.chesstier.academy.training

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.training.learn.Medal
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingAnswer
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-ACA-21 a AC-ACA-23 (#979): prints do treino da Italiana (pacote real) em retrato 360x800, paisagem 800x360 e fonte 1,3, em build/screenshots/training-learn. */
class TrainingLearnPrintsScreenshotTest {
    private val out = File("build/screenshots/training-learn").apply { mkdirs() }
    private val pack: TrainingPack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    private val noActions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun TrainingFlow.rest() { while (settling != null) settled() }

    private fun shoot(name: String, flow: TrainingFlow, chapters: Boolean = false) {
        listOf(Triple("retrato", 360, 800) to 1f, Triple("retrato-fonte13", 360, 800) to 1.3f, Triple("paisagem", 800, 360) to 1f).forEach { (vp, font) ->
            val (label, w, h) = vp
            var ctx = trainingContext(TrainingSubject(pack.id, null, null, null), flow, null, null)
            if (chapters) ctx = ctx.copy(chapters = listOf(ChapterRow(1, 0, 4, 3), ChapterRow(2, 4, 4, 2), ChapterRow(3, 8, 3, 0)), chapter = 2, medal = Medal.BRONZE)
            val scene = ImageComposeScene(w * 2, h * 2, Density(2f, font)) { ChessTierTheme(night = false) { AppBoard { PaperBackground { TrainingScreen(flow.view(), ctx, null, noActions) } } } }
            scene.render(0); scene.render(250_000_000L)
            // A seta do ChessBoard cresce em 450 ms: avança o relógio até o fim, senão o print pega o primeiro quadro, sem seta.
            for (ms in 500L..2_000L step 250L) scene.render(ms * 1_000_000L)
            val image = scene.render(2_500_000_000L)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-$label.png").writeBytes(bytes)
        }
    }

    @Test fun printsOfTheLearnFlow() {
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
        shoot("intro-capitulos", flow, chapters = true)
        flow.start(); flow.rest()
        shoot("1-guiado-so-a-seta", flow)
        assertIs<TrainingAnswer.Right>(flow.play("e2", "e4")); flow.rest()
        shoot("2-pergunta-do-plano", flow)
        val q = checkNotNull(assertIs<TrainingView.Run>(flow.view()).learned?.quiz)
        flow.answerQuiz(q.correct)
        shoot("3-acertou-plano-revelado", flow)
    }
}
