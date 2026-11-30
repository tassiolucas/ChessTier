package app.chesstier.academy.training

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.BoardFrame
import app.chesstier.training.session.Settle
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingHeading
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #486: the training board faces the pack's side (Black on the bottom for a Black opening) and the phase-end pause. Prints go to build/screenshots/training-board. */
class TrainingBoardSideScreenshotTest {
    private companion object { const val SETTLE_NS = 1_000_000_000L }
    private val out = File("build/screenshots/training-board").apply { mkdirs() }
    private fun pack(id: String): TrainingPack =
        TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/$id.json").readText())!!
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun flow(p: TrainingPack) = TrainingFlow(p, checkNotNull(TrainingSession.of(p)))
    private fun TrainingFlow.rest() { while (settling != null) settled() }

    private fun shoot(name: String, p: TrainingPack, view: TrainingView) {
        val ctx = TrainingContext(p.title, TrainingHeading.moves(""), p.side == PackSide.WHITE, TrainingHeading.levels(1, 3), null, null, null)
        listOf(false, true).forEach { night ->
            val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) { PaperBackground { TrainingScreen(view, ctx, null, actions) } }
            }
            scene.render(0)
            scene.render(SETTLE_NS / 4) // arrows (450 ms) and the last-move highlight (220 ms) animate: step the clock past them
            val image = scene.render(SETTLE_NS)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
        }
    }

    /** First student move of a Black opening: the board is already settled with White's move played, Black at the bottom. */
    @Test fun blackOpening() {
        val p = pack("siciliana-najdorf")
        assertTrue(p.side == PackSide.BLACK)
        val f = flow(p).also { it.start(); it.rest() }
        shoot("abertura-de-pretas", p, assertIs<TrainingView.Run>(f.view()))
    }

    @Test fun birdGuided() {
        val p = pack("bird")
        val f = flow(p).also { it.start() }
        val move = f.view().let { assertIs<TrainingView.Run>(it).arrows.single() }
        f.play(move.from, move.to); f.rest()
        shoot("bird-guiado", p, assertIs<TrainingView.Run>(f.view()))
    }

    /** The last move of a phase: it stays highlighted with "Fase concluída" before the next phase fades in. */
    @Test fun birdPhaseDone() {
        val p = pack("bird")
        val f = flow(p).also { it.start() }
        var last: TrainingView.Settling? = null
        var guard = 0
        while (guard++ < 60 && (f.view() !is TrainingView.Run || (f.view() as TrainingView.Run).phase == app.chesstier.training.session.RunPhase.GUIDED)) {
            val a = (f.view() as? TrainingView.Run)?.arrows?.firstOrNull() ?: break
            f.play(a.from, a.to)
            (f.view() as? TrainingView.Settling)?.let { last = it }
            f.rest()
        }
        val s = checkNotNull(last)
        assertTrue(s.settle.completed)
        shoot("bird-fase-concluida", p, TrainingView.Settling(Settle(listOf(s.settle.frames.last().copy(holdMs = 0)), true), s.settle.lastFen))
    }
}
