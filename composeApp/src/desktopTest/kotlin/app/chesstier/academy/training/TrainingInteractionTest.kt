package app.chesstier.academy.training

import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** #557: the board's `onMove` sends no piece, and the flow still takes a pawn to the last rank. */
class TrainingInteractionTest {
    @Test fun aPawnDroppedOnTheLastRankBecomesAQueen() {
        val pack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/endgames/regra-do-quadrado.json").readText())!!
        val session = checkNotNull(TrainingSession.of(pack))
        val flow = TrainingFlow(pack, session)
        flow.start()
        var queens = 0
        repeat(200) {
            while (flow.settling != null) flow.settled()
            val move = session.lineMove ?: return@repeat
            val before = session.fen
            trainingInteraction(flow) { it() }.onMove(move.from, move.to)
            if (move.promotion != null) { queens++; assertEquals(false, session.fen == before, "promotion refused: $before") }
        }
        assertEquals(true, queens > 0)
    }
}
