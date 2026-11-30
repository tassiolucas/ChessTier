package app.chesstier.academy.training

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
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
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * #557: on the training screen a promotion move of the line (rei-peao-oposicao, e7→e8) goes through the board's own
 * interaction with no piece, is accepted, the queen appears and the session goes on. Prints (360x640, day/night) go to build/screenshots/training-promotion.
 */
class TrainingPromotionScreenshotTest {
    private val out = File("build/screenshots/training-promotion").apply { mkdirs() }
    private val pack: TrainingPack =
        TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/endgames/rei-peao-oposicao.json").readText())!!
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun TrainingFlow.rest() { while (settling != null) settled() }

    private fun shoot(name: String, flow: TrainingFlow) {
        val ctx = trainingContext(TrainingSubject(pack.id, null, null, null), flow, null, null)
        listOf(false, true).forEach { night ->
            val scene = ImageComposeScene(360 * 2, 640 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) { PaperBackground { TrainingScreen(flow.view(), ctx, null, actions) } }
            }
            scene.render(0)
            scene.render(250_000_000L)
            val image = scene.render(1_000_000_000L)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
        }
    }

    @Test fun promotionMoveOfTheLineIsAcceptedFromTheBoardAndShowsTheQueen() {
        val session = checkNotNull(TrainingSession.of(pack))
        val flow = TrainingFlow(pack, session)
        flow.start()
        var guard = 0
        // Plays the line until the student's next move is a promotion.
        while (guard++ < 100) {
            flow.rest()
            val move = assertNotNull(session.lineMove, "the line ended before any promotion")
            if (ChessGame.fromFen(session.fen).promotionChoices(move.from, move.to).isNotEmpty()) break
            assertIs<TrainingAnswer.Right>(flow.play(move.from, move.to))
        }
        val promotion = checkNotNull(session.lineMove)
        val beforeFen = session.fen
        shoot("antes", flow)

        val interaction = trainingInteraction(flow) { it() }
        assertTrue(interaction.canPick(promotion.from))
        assertTrue(promotion.to in interaction.targetsFrom(promotion.from))
        interaction.onMove(promotion.from, promotion.to) // what the board does on the drop: no piece

        val settling = assertIs<TrainingView.Settling>(flow.view(), "the move was refused")
        val playedFen = settling.settle.frames.first { it.moved == promotion.from to promotion.to }.fen
        assertEquals('Q', ChessGame.fromFen(playedFen).pieceAt(promotion.to)?.uppercaseChar(), "no queen on ${promotion.to}: $playedFen")
        shoot("depois-lance", flow) // the board settling with the queen on e8
        flow.rest()
        assertTrue(session.fen != beforeFen, "the position did not advance")
        shoot("depois-proxima", flow)
    }
}
