package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachingChoice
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** 1.e4 d5 2.Qg4?? opens a teaching moment; the player asks for hints before seeing the answer. */
class HintLadderFacadeTest {
    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    @Test
    fun threeHintRequestsShowTheRungsInOrderAndOnlyTheThirdHasTheArrow() = runTest {
        val board = MockChessnutBoard()
        val facade = TrainingFacade(
            random = Random(1), board = board, engine = TeachEngine("d7d5", "c8g4"), analyst = MaterialAnalysisEngine(),
            sessions = SessionRepository(InMemoryKeyValueStore()),
        )
        kotlinx.coroutines.coroutineScope {
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("e2e4")
            val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
            real { facade.teaching.first { it != null } }
            assertNull(facade.ladderHint.value, "no hint before the player asks")
            val shown = List(3) { assertNotNull(facade.requestLadderHint()) }
            assertEquals(listOf(1, 2, 3), shown.map { it.level })
            assertEquals(listOf(false, false, true), shown.map { it.arrow != null })
            assertEquals(shown[2], facade.ladderHint.value)
            assertEquals(shown[2], facade.requestLadderHint(), "after the last rung it keeps showing it")
            val best = facade.analyses.value.last { it.ply == 3 }.bestUci
            assertEquals(best, shown[2].arrow?.let { it.from + it.to })
            assertEquals(shown[2].squares, board.ledSquares, "the last rung lights the best move on the board")
            facade.resolveTeaching(TeachingChoice.CONTINUE)
            real { play.await() }
            assertNull(facade.ladderHint.value, "the hint goes away with the moment")
        }
    }

    @Test
    fun noHintWithoutAnOpenTeachingMoment() = runTest {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = TeachEngine(), analyst = MaterialAnalysisEngine(),
            sessions = SessionRepository(InMemoryKeyValueStore()),
        )
        facade.startGame(PlayerColor.WHITE)
        assertNull(facade.requestLadderHint())
        assertNull(facade.ladderHint.value)
    }
}
