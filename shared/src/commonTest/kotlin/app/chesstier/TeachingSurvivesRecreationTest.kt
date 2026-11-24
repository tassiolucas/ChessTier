package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * #632: a font/theme change recreates the Activity and cancels the screen's coroutine scope, the one that launched the
 * player's move. The pending teaching moment, the turn and the paused clock must survive that (like the screen state in #611).
 */
class TeachingSurvivesRecreationTest {
    private fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d7d5", "c8g4"),
        analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
    )

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    @Test
    fun cancellingTheScreenScopeKeepsTheTeachingMomentAndTheClockPaused() = runTest {
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            val screenScope = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) { f.simulateUci("d1g4") }
            real { f.teaching.first { it != null } }
            screenScope.cancel() // Activity recreated: the screen scope is gone, the move must go on
            real { delay(300) }
            assertNotNull(f.teaching.value, "the teaching moment was lost")
            val frozen = PlayerColor.entries.map { assertNotNull(f.remainingMs(it)) }
            real { delay(300) }
            assertEquals(frozen, PlayerColor.entries.map { assertNotNull(f.remainingMs(it)) }, "a clock ran during the teaching moment")
            f.resolveTeaching(TeachingChoice.CONTINUE)
            real { f.moves.first { it.size >= 4 } } // 1.e4 d5 2.Qg4 Bg4: the opponent answered
            assertTrue(f.moves.value.size >= 4)
        }
    }
}
