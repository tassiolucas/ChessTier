package app.chesstier.training.session

import app.chesstier.TrainingFacade
import app.chesstier.chess.ChessGame
import app.chesstier.coach.director.RetryVerdict
import app.chesstier.coach.director.RetryJudge
import app.chesstier.board.MockChessnutBoard
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val file = File("../composeApp/src/commonMain/composeResources/files/training/openings/nimzo-india-rubinstein.json")

class ShippedPackSessionTest {
    @Test fun facadeBuildsASessionFromTheShippedPack() {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        val s = assertNotNull(facade.trainingSession(file.readText()))
        assertEquals(TrainingStage.INTRO, s.stage)
        assertNull(facade.trainingSession("{not json"))
    }

    @Test fun forLineJudgesOnlyTheLineMove() {
        val j = assertNotNull(RetryJudge.forLine(ChessGame.STARTING_FEN, "e2e4"))
        assertEquals("e4", j.bestSan)
        assertEquals(RetryVerdict.BEST, j.judge("e2e4")); assertEquals(RetryVerdict.WORSE, j.judge("d2d4"))
        assertNull(RetryJudge.forLine(ChessGame.STARTING_FEN, "e2e5"))
    }
}
