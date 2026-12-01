package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import app.chesstier.sim.OponenteRoteirizado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-PAR-04 (#632): with the teaching moment pending, a font/theme change recreates the Activity (screen scope cancelled, the
 * composition dropped and built again, onStop/onStart on the facade). The three choice buttons must come back, the clocks must stay
 * frozen and, after the choice, the opponent must answer.
 */
@OptIn(ExperimentalTestApi::class)
class TeachingSurvivesRecreationScreenTest {
    @Test
    fun theTeachingMomentButtonsAndFrozenClockSurviveARecreation() {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(),
            engine = OponenteRoteirizado(listOf("e7e6", "a7a6", "b7b6")),
            sessions = SessionRepository(InMemoryKeyValueStore()),
        )
        runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.ALWAYS); facade.startGame(PlayerColor.WHITE) }
        runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
            mainClock.autoAdvance = false
            fun until(what: String, ms: Long = 60_000, cond: () -> Boolean) {
                val end = System.currentTimeMillis() + ms
                while (!cond()) {
                    check(System.currentTimeMillis() < end) { "timeout: $what; moves=${facade.moves.value} teaching=${facade.teaching.value != null}" }
                    Thread.sleep(20); mainClock.advanceTimeBy(50)
                }
            }
            fun buttons() = onAllNodesWithTag("teaching-choice").fetchSemanticsNodes().size
            var alive by mutableStateOf(true)
            setContent { ChessTierTheme(night = false) { PaperBackground { if (alive) Box { PlayScreen(facade, {}, false, {}, {}) } } } }
            runBlocking {
                facade.simulateUci("e2e3"); until("reply 1") { facade.moves.value.size >= 2 }
                facade.simulateUci("d1h5"); until("reply 2") { facade.moves.value.size >= 4 }
            }
            val screenScope = CoroutineScope(Job() + Dispatchers.Default)
            screenScope.launch { facade.simulateUci("h5h7") } // the move comes from the screen scope, like PlayScreen's
            until("teaching moment") { facade.teaching.value != null }
            until("buttons") { buttons() > 0 }
            val frozen = PlayerColor.entries.map { assertNotNull(facade.remainingMs(it)) }

            // Recreation: scope cancelled, composition dropped, onStop/onStart (pauseForBackground/resumeFromBackground), new composition.
            screenScope.cancel()
            runBlocking { facade.pauseForBackground() }
            alive = false; waitForIdle()
            runBlocking { facade.resumeFromBackground() }
            alive = true; waitForIdle()

            until("buttons after the recreation") { buttons() > 0 }
            assertNotNull(facade.teaching.value, "AC-PAR-04: the teaching moment was lost")
            repeat(10) { mainClock.advanceTimeBy(100); Thread.sleep(50) }
            assertEquals(frozen, PlayerColor.entries.map { assertNotNull(facade.remainingMs(it)) }, "AC-PAR-04: a clock ran during the teaching moment")

            runBlocking { facade.resolveTeaching(TeachingChoice.CONTINUE) }
            until("the opponent answers after the choice") { facade.moves.value.size >= 6 }
            assertTrue(facade.teaching.value == null)
        }
    }
}
