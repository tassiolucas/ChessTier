package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 1.a4 b5 2.Ra3 b4: the pawn on b4 threatens the rook on a3 (#62); a pawn for a knight (200 cp) is below the 300 cp alert cutoff (#561). */
class ThreatFacadeTest {
    private fun facade(vararg replies: String) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine(*replies),
        analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
    )

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    private suspend fun TrainingFacade.play(vararg uci: String) = uci.forEach { move ->
        real { simulateUci(move) }
        real { while (analyses.value.size < moves.value.size) kotlinx.coroutines.delay(20) }
    }

    private fun TrainingFacade.alerts() = coachFeed.value.count { "Cuidado" in it }

    @Test
    fun theCriticalMomentIsAlertedOnceNotOnEveryMove() = runTest {
        val f = facade("b7b5", "b5b4", "a7a6", "a6a5")
        f.setTeachMode(app.chesstier.coach.director.TeachMode.NEVER) // h3 leaves the rook en prise: no teaching pause, only the alert is under test
        f.startGame(PlayerColor.WHITE)
        f.play("a2a4", "a1a3")
        real { while (f.alerts() == 0) kotlinx.coroutines.delay(20) }
        assertEquals(1, f.alerts())
        f.play("h2h3") // the threat on a3 is still there, but it was already said
        assertEquals(1, f.alerts(), f.coachFeed.value.toString())
    }
}
