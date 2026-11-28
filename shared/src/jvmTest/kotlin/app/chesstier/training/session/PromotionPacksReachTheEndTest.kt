package app.chesstier.training.session

import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val root = File("../composeApp/src/commonMain/composeResources/files/training")

private fun packsWithPromotion(): List<Pair<String, TrainingPack>> =
    root.walkTopDown().filter { it.extension == "json" }
        .map { it.nameWithoutExtension to assertNotNull(TrainingPackReader.parse(it.readText()), it.path) }
        .filter { (_, p) -> p.lines.any { l -> l.moves.any { '=' in it.san } } }
        .toList()

/** #557: the screen calls `flow.play(from, to)` with no piece; a promotion move of the line must still be accepted and the session must reach the end. */
class PromotionPacksReachTheEndTest {
    @Test fun thereAreShippedPacksWithPromotion() {
        val ids = packsWithPromotion().map { it.first }
        assertTrue("rei-peao-oposicao" in ids && "regra-do-quadrado" in ids, "found: $ids")
    }

    @Test fun everyPackWithPromotionIsPlayedToTheEndThroughTheFlowWithoutAPiece() {
        for ((id, pack) in packsWithPromotion()) {
            val session = assertNotNull(TrainingSession.of(pack), id)
            val flow = TrainingFlow(pack, session)
            flow.start()
            var promotions = 0
            var guard = 0
            while (flow.stage != TrainingStage.DONE) {
                while (flow.settling != null) flow.settled()
                if (flow.stage == TrainingStage.DONE) break
                val move = assertNotNull(session.lineMove, "$id: ${flow.stage} asks for a move but the line has none")
                val promotes = ChessGame.fromFen(session.fen).promotionChoices(move.from, move.to).isNotEmpty()
                if (promotes) promotions++
                assertIs<TrainingAnswer.Right>(flow.play(move.from, move.to), "$id: ${flow.stage} ${move.from}${move.to}")
                assertTrue(++guard < 500, "$id: never ends")
            }
            assertTrue(promotions > 0, "$id: the run never met its promotion move")
            assertEquals(TrainingStage.DONE, flow.stage)
        }
    }
}
