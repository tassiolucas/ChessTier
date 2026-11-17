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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 1.e4 d5 2.Nc3 d4: the pawn on d4 threatens the knight on c3 (#62). */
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
    fun askThreatNamesTheAttackedPiece() = runTest {
        val f = facade("d7d5", "d5d4")
        f.startGame(PlayerColor.WHITE)
        f.play("e2e4", "b1c3")
        assertEquals("c3", f.askThreat()?.target)
        assertTrue(f.coachFeed.value.first().contains("c3"), f.coachFeed.value.toString())
    }

    @Test
    fun askThreatInAQuietPositionSaysThereIsNone() = runTest {
        val f = facade("d7d5")
        f.startGame(PlayerColor.WHITE)
        f.play("e2e4")
        assertNull(f.askThreat())
        assertTrue("não ameaça" in f.coachFeed.value.first())
    }

    @Test
    fun guessingTheRightSquareIsConfirmedAndAWrongOneIsCorrected() = runTest {
        val f = facade("d7d5", "d5d4")
        f.startGame(PlayerColor.WHITE)
        f.play("e2e4", "b1c3")
        assertFalse(f.guessThreat("e4"))
        assertTrue("Não é aí" in f.coachFeed.value.first() && "c3" in f.coachFeed.value.first())
        assertTrue(f.guessThreat("c3"))
        assertTrue(f.coachFeed.value.first().startsWith("Isso!"))
    }

    @Test
    fun theCriticalMomentIsAlertedOnceNotOnEveryMove() = runTest {
        val f = facade("d7d5", "d5d4", "a7a6", "a6a5")
        f.startGame(PlayerColor.WHITE)
        f.play("e2e4", "b1c3")
        real { while (f.alerts() == 0) kotlinx.coroutines.delay(20) }
        assertEquals(1, f.alerts())
        f.play("h2h3") // the threat on c3 is still there, but it was already said
        assertEquals(1, f.alerts(), f.coachFeed.value.toString())
    }
}
