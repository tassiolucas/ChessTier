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

    /**
     * AC-PAR-04 (#632, QA no emulador): after the recreation (screen scope cancelled, onStop/onStart on the facade) and the
     * choice, the opponent answers and the PLAYER's clock must run again on his turn (it froze at 0:37).
     */
    @Test
    fun acPar04PlayerClockRunsAgainAfterARecreationAndTheChoice() = runTest {
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            val screenScope = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) { f.simulateUci("d1g4") }
            real { f.teaching.first { it != null } }
            screenScope.cancel()
            f.pauseForBackground(); f.resumeFromBackground() // onStop/onStart of the recreation
            f.pauseGame(); f.resumeGame() // the screen's lifecycle observer (ON_PAUSE/ON_RESUME)
            assertNotNull(f.teaching.value, "the teaching moment was lost")
            f.resolveTeaching(TeachingChoice.CONTINUE)
            real { f.moves.first { it.size >= 4 } }
            val before = assertNotNull(f.remainingMs(PlayerColor.WHITE))
            real { delay(600) }
            val after = assertNotNull(f.remainingMs(PlayerColor.WHITE))
            assertTrue(before != after, "AC-PAR-04: the player's clock is frozen on his turn ($before == $after)")
        }
    }

    /**
     * AC-PAR-04 (#632, QA no emulador, atalho `fala=ensino`): the panel opens while the PLAYER's clock runs. The recreation
     * (onPause/onResume) used to stop it for good: resume skipped (panel open) but the "paused by background" mark was cleared.
     */
    @Test
    fun acPar04ClockHeldByBackgroundResumesWhenTheTeachingPanelCloses() = runTest {
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4"); real { f.moves.first { it.size >= 2 } } // 1.e4 d5: the player's turn, his clock runs
            real { f.playDebugSpeech(app.chesstier.qa.DebugFreeSpeech.TEACHING) }
            assertNotNull(f.teaching.value)
            f.pauseForBackground(); f.resumeFromBackground() // onPause/onResume of the recreation, panel still open
            f.resolveTeaching(TeachingChoice.CONTINUE)
            real { f.teaching.first { it == null } }
            real { delay(300) }
            val before = assertNotNull(f.remainingMs(PlayerColor.WHITE))
            real { delay(600) }
            val after = assertNotNull(f.remainingMs(PlayerColor.WHITE))
            assertTrue(before != after, "AC-PAR-04: the player's clock is frozen on his turn ($before == $after)")
        }
    }
}
