package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 1.e4 d5 2.Qg4?? opens a teaching moment; the player answers "try again" and looks for a better move (#63). */
class RetryFacadeTest {
    private fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d7d5", "c8g4", "g8f6", "b8c6"),
        analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
    )

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    /** Plays the mistake, asks for [hints] rungs, answers RETRY, then plays [retryMove] (null = the engine's best). */
    private suspend fun scenario(hints: Int, retryMove: String?): TrainingFacade {
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            val play = async(Dispatchers.Default) { f.simulateUci("d1g4") }
            real { f.teaching.first { it != null } }
            repeat(hints) { f.requestLadderHint() }
            val best = f.analyses.value.last { it.ply == 3 }.bestUci!!
            f.resolveTeaching(TeachingChoice.RETRY)
            real { play.await() }
            assertEquals(2, f.moves.value.size, "the mistake is taken back")
            real { f.simulateUci(retryMove ?: best) }
        }
        return f
    }

    @Test
    fun retryThenBestMoveWithoutHintPraisesAndRecordsFoundAlone() = runTest {
        val f = scenario(hints = 0, retryMove = null)
        assertEquals(1, f.profile.value.retriesFoundAlone)
        assertEquals(0, f.profile.value.retriesFoundWithHint)
        assertTrue(f.coachFeed.value.any { "sozinho" in it }, f.coachFeed.value.toString())
        assertEquals(4, f.moves.value.size, "the game goes on: the opponent answers the new move")
    }

    @Test
    fun retryThenBestMoveAfterAHintRecordsFoundWithHint() = runTest {
        val f = scenario(hints = 1, retryMove = null)
        assertEquals(0, f.profile.value.retriesFoundAlone)
        assertEquals(1, f.profile.value.retriesFoundWithHint)
        assertTrue(f.coachFeed.value.none { "sozinho" in it }, "with a hint it is not praised as alone")
    }

    @Test
    fun retryThenAnotherWeakMoveExplainsTheDifferenceAndRecordsNothing() = runTest {
        val f = scenario(hints = 0, retryMove = "a2a3")
        assertEquals(0, f.profile.value.retriesFoundAlone + f.profile.value.retriesFoundWithHint)
        val line = f.coachFeed.value.first { "Ainda não" in it }
        // The difference, not just "not yet": what the best move was and what it did that a3 does not.
        assertTrue("O melhor era" in line && "porque" in line, line)
    }

    @Test
    fun retryThenAnotherBlunderReopensTheTeachingMoment() = runTest {
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            val first = async(Dispatchers.Default) { f.simulateUci("d1g4") }
            real { f.teaching.first { it != null } }
            f.resolveTeaching(TeachingChoice.RETRY)
            real { first.await() }
            assertEquals(2, f.moves.value.size)
            // 2.Bc4?? hangs the bishop to ...dxc4: the moment opens a second time, after the "not yet" line.
            val second = async(Dispatchers.Default) { f.simulateUci("f1c4") }
            val moment = real { f.teaching.first { it != null } }
            assertEquals(3, moment!!.ply)
            assertTrue(f.coachFeed.value.any { "Ainda não" in it }, f.coachFeed.value.toString())
            f.resolveTeaching(TeachingChoice.CONTINUE)
            real { second.await() }
            assertEquals(0, f.profile.value.retriesFoundAlone + f.profile.value.retriesFoundWithHint)
        }
    }
}
