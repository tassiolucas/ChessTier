package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.coach.swap.SwapAttempt
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The challenge lives beside the game: 1.e4 d5 2.Qg4?? opens a teaching moment; the player may sit in Black's seat. */
class SwapChallengeFacadeTest {
    private class Rig {
        val board = MockChessnutBoard()
        val store = InMemoryKeyValueStore()
        val engine = TeachEngine("d7d5", "c8g4")
        val facade = TrainingFacade(
            random = Random(1), board = board, engine = engine, analyst = MaterialAnalysisEngine(),
            sessions = SessionRepository(store),
        )
        fun savedMoves() = SessionRepository(store).load()?.movesUci
    }

    private data class Outcome(
        val moves: List<String>, val fen: String?, val placement: String?, val savedMoves: List<String>?,
        val engineCalls: Int, val teachingOpen: Boolean, val leds: Set<String>,
    )

    private fun Rig.outcome() = Outcome(
        facade.moves.value, facade.fen.value, board.lastPlacement.value, savedMoves(),
        engine.calls, facade.teaching.value != null, board.ledSquares,
    )

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    /** Plays 1.e4 d5 2.Qg4?? and waits for the teaching moment, which holds the opponent. */
    private suspend fun kotlinx.coroutines.CoroutineScope.openMoment(rig: Rig): kotlinx.coroutines.Deferred<Unit> {
        rig.facade.startGame(PlayerColor.WHITE)
        rig.facade.simulateUci("e2e4")
        val play = async(Dispatchers.Default) { rig.facade.simulateUci("d1g4") }
        real { rig.facade.teaching.first { it != null } }
        return play
    }

    private suspend fun scenario(choice: TeachingChoice, viaSwap: Boolean): Outcome {
        val rig = Rig()
        kotlinx.coroutines.coroutineScope {
            val play = openMoment(rig)
            if (viaSwap) {
                assertTrue(rig.facade.beginSwap())
                assertEquals(SwapAttempt.Best, rig.facade.swapMove("c8g4"))
                rig.facade.leaveSwap(choice)
            } else {
                rig.facade.resolveTeaching(choice)
            }
            real { play.await() }
        }
        return rig.outcome()
    }

    @Test
    fun swapMoveStaysOutOfHistoryBoardAndSavedGame() = runTest {
        val rig = Rig()
        kotlinx.coroutines.coroutineScope {
            val play = openMoment(rig)
            val before = rig.outcome()
            assertTrue(rig.facade.beginSwap())
            assertEquals(SwapAttempt.Best, rig.facade.swapMove("c8g4"))
            assertEquals(SwapAttempt.Wrong, rig.facade.swapMove("a7a6"))
            assertEquals(before, rig.outcome(), "the challenge changed history, Chessnut, session or the waiting opponent")
            assertEquals(listOf("e4", "d5", "Qg4"), rig.facade.moves.value)
            rig.facade.leaveSwap(TeachingChoice.CONTINUE)
            real { play.await() }
        }
    }

    @Test
    fun swapNeedsAnOpenTeachingMoment() = runTest {
        val rig = Rig()
        rig.facade.startGame(PlayerColor.WHITE)
        assertFalse(rig.facade.beginSwap())
        assertNull(rig.facade.swap.value)
        assertNull(rig.facade.swapMove("c8g4"))
    }

    @Test
    fun swapRejectsAnIllegalMoveWithoutCountingIt() = runTest {
        val rig = Rig()
        kotlinx.coroutines.coroutineScope {
            val play = openMoment(rig)
            assertTrue(rig.facade.beginSwap())
            assertNull(rig.facade.swapMove("e2e4"))
            assertEquals(0, assertNotNull(rig.facade.swap.value).attempts)
            rig.facade.swapMove("a7a6")
            assertEquals(SwapAttempt.Wrong, rig.facade.swap.value?.last)
            assertEquals(1, rig.facade.swap.value?.attempts)
            rig.facade.leaveSwap(TeachingChoice.CONTINUE)
            real { play.await() }
        }
    }

    @Test
    fun leavingByTakebackEndsWhereTheCurrentTakebackEnds() = runTest {
        val control = scenario(TeachingChoice.TAKEBACK, viaSwap = false)
        assertEquals(listOf("e4", "d5"), control.moves)
        assertEquals(control, scenario(TeachingChoice.TAKEBACK, viaSwap = true))
    }

    @Test
    fun leavingByContinueEndsWhereTheCurrentOpponentReplyEnds() = runTest {
        val control = scenario(TeachingChoice.CONTINUE, viaSwap = false)
        assertEquals(listOf("e4", "d5", "Qg4", "Bxg4"), control.moves)
        assertEquals(control, scenario(TeachingChoice.CONTINUE, viaSwap = true))
    }

    @Test
    fun leavingClearsTheChallenge() = runTest {
        val rig = Rig()
        kotlinx.coroutines.coroutineScope {
            val play = openMoment(rig)
            assertTrue(rig.facade.beginSwap())
            rig.facade.leaveSwap(TeachingChoice.TAKEBACK)
            real { play.await() }
            assertNull(rig.facade.swap.value)
            assertNull(rig.facade.swapMove("c8g4"))
        }
    }

    @Test
    fun answeringTheMomentDirectlyAlsoClosesTheChallenge() = runTest {
        val rig = Rig()
        kotlinx.coroutines.coroutineScope {
            val play = openMoment(rig)
            assertTrue(rig.facade.beginSwap())
            rig.facade.resolveTeaching(TeachingChoice.CONTINUE)
            real { play.await() }
            assertNull(rig.facade.swap.value)
        }
    }
}
