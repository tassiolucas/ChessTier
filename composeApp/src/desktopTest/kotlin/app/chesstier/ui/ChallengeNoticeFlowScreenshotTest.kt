package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.game.PlayerColor
import app.chesstier.journey.Roster
import app.chesstier.sim.OponenteRoteirizado
import app.chesstier.ui.kit.TypingSpeechBubble
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #1008 and #1010 on the real match screen: the clock held while the challenge notice is open (AC-PAR-11), the page of the notice
 * surviving a rotation (AC-PAR-12), the ⋮ menu opening by touch (AC-PAR-13), the last tap of the notice (AC-PAR-14, AC-PAR-15)
 * and the "Primeira partida" dialog (AC-LAY-21).
 */
@OptIn(ExperimentalTestApi::class)
class ChallengeNoticeFlowScreenshotTest {
    private val raffi = Roster.forFloor(2)!!
    private val page1 = "Desafio contra o Raffi · nível 400–800"
    private val page3 = "Vença para conquistar o andar."

    private fun newFacade(): TrainingFacade {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = OponenteRoteirizado(emptyList()),
            progress = LocalProgressRepository(InMemoryKeyValueStore()),
        )
        runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.NEVER) }
        facade.beginChallenge(2)
        return facade
    }

    private fun ComposeUiTest.screen(facade: TrainingFacade, showIntro: () -> Boolean = { false }, onIntro: () -> Unit = {}) {
        val coach = momentCoach(CoachCharacters.Sarah, raffi)
        setContent {
            ChessTierTheme(night = false) {
                androidx.compose.runtime.CompositionLocalProvider(LocalCoach provides coach) {
                    PaperBackground { Box { PlayScreen(facade, {}, showIntro(), onIntro, {}, opponentId = raffi.id) } }
                }
            }
        }
        waitUntil(timeoutMillis = 30_000L) { facade.gameActive.value && facade.moves.value.isEmpty() }
    }

    private fun ComposeUiTest.readNotice() {
        waitUntil(timeoutMillis = 10_000L) { onAllText(page1) }
        onNodeWithTag("speech-bubble").performClick()
        waitUntil(timeoutMillis = 10_000L) { onAllText("Ele ajusta a força conforme a partida.") }
        onNodeWithTag("speech-bubble").performClick()
        waitUntil(timeoutMillis = 10_000L) { onAllText(page3) }
    }

    private fun ComposeUiTest.onAllText(text: String) = onAllNodesWithTextCount(text) > 0
    private fun ComposeUiTest.onAllNodesWithTextCount(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test fun `AC-PAR-11 the clock stands still while the challenge notice is open and runs when it closes`() = runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
        val facade = newFacade()
        screen(facade)
        Thread.sleep(500); waitForIdle()
        val held = facade.remainingMs(PlayerColor.WHITE)!!
        Thread.sleep(1_500); waitForIdle()
        assertEquals(held, facade.remainingMs(PlayerColor.WHITE), "AC-PAR-11: the clock ran while the notice was open")
        readNotice()
        onNodeWithTag("speech-bubble").performClick() // last page: the notice closes
        waitForIdle()
        val atClose = facade.remainingMs(PlayerColor.WHITE)!!
        Thread.sleep(1_500); waitForIdle()
        assertTrue(kotlin.math.abs(atClose - facade.remainingMs(PlayerColor.WHITE)!!) >= 1_000, "AC-PAR-11: the clock did not run after the notice closed")
    }

    @Test fun `AC-PAR-11 outside the challenge notice the clock keeps its rule and runs from the opening`() = runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = OponenteRoteirizado(emptyList()),
            progress = LocalProgressRepository(InMemoryKeyValueStore()),
        )
        runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.NEVER); facade.startGame(PlayerColor.WHITE) }
        setContent { ChessTierTheme(night = false) { PaperBackground { Box { PlayScreen(facade, {}, false, {}, {}) } } } }
        waitForIdle()
        val first = facade.remainingMs(PlayerColor.WHITE)!!
        Thread.sleep(1_500); waitForIdle()
        assertTrue(kotlin.math.abs(first - facade.remainingMs(PlayerColor.WHITE)!!) >= 1_000, "AC-PAR-11: the rule of the clock outside the notice changed")
    }

    @Test fun `AC-PAR-12 the page of the notice survives a recreation of the activity (theme, font)`() = runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
        val pages = listOf("um", "dois", "tres")
        // A recreation (rotation, font change): the composition is dropped and built again over the state that was saved.
        var alive by mutableStateOf(true)
        var registry = SaveableStateRegistry(null) { true }
        setContent {
            if (alive) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    ChessTierTheme(night = false) { PaperBackground { TypingSpeechBubble(pages) } }
                }
            }
        }
        waitUntil(timeoutMillis = 10_000L) { onAllNodesWithTextCount("um") > 0 }
        onNodeWithTag("speech-bubble").performClick()
        waitUntil(timeoutMillis = 10_000L) { onAllNodesWithTextCount("dois") > 0 }
        val saved = registry.performSave()
        alive = false; waitForIdle()
        registry = SaveableStateRegistry(saved) { true }
        alive = true; waitForIdle()
        onNodeWithText("dois").assertExists()
        onNodeWithText("um").assertDoesNotExist()
    }

    /** The same composition of the real screen, resized from portrait to landscape and back: no recreation, the layout switches (manifest configChanges). */
    private fun ComposeUiTest.rotatingScreen(facade: TrainingFacade, landscape: () -> Boolean) {
        val coach = momentCoach(CoachCharacters.Sarah, raffi)
        setContent {
            ChessTierTheme(night = false) {
                androidx.compose.runtime.CompositionLocalProvider(LocalCoach provides coach) {
                    PaperBackground {
                        val size = if (landscape()) androidx.compose.ui.unit.DpSize(800.dp, 360.dp) else androidx.compose.ui.unit.DpSize(360.dp, 800.dp)
                        Box(Modifier.requiredSize(size)) { PlayScreen(facade, {}, false, {}, {}, opponentId = raffi.id) }
                    }
                }
            }
        }
        waitUntil(timeoutMillis = 30_000L) { facade.gameActive.value && facade.moves.value.isEmpty() }
    }

    @Test fun `AC-PAR-12 the page of the notice stays when the same screen is rotated to landscape and back`() = runSkikoComposeUiTest(size = Size(1600f, 1600f), density = Density(2f, 1f)) {
        val facade = newFacade()
        var landscape by mutableStateOf(false)
        rotatingScreen(facade) { landscape }
        val page2 = "Ele ajusta a força conforme a partida."
        waitUntil(timeoutMillis = 10_000L) { onAllText(page1) }
        onNodeWithTag("speech-bubble").performClick()
        waitUntil(timeoutMillis = 10_000L) { onAllText(page2) }
        for (turn in 1..2) {
            landscape = !landscape; waitForIdle()
            onNodeWithText(page2).assertExists()
            assertEquals(0, onAllNodesWithTextCount(page1), "AC-PAR-12: back on page 1 after turning (turn $turn)")
        }
        // Page 3: the clock stays held and the last tap still closes the notice, across the turns.
        onNodeWithTag("speech-bubble").performClick()
        waitUntil(timeoutMillis = 10_000L) { onAllText(page3) }
        val held = facade.remainingMs(PlayerColor.WHITE)!!
        for (turn in 1..2) {
            landscape = !landscape; waitForIdle()
            onNodeWithText(page3).assertExists()
            assertEquals(0, onAllNodesWithTextCount(page2), "AC-PAR-12: back to page 2 after turning (turn $turn)")
        }
        Thread.sleep(1_500); waitForIdle()
        assertEquals(held, facade.remainingMs(PlayerColor.WHITE), "AC-PAR-12: the clock ran while the notice was open")
        onNodeWithTag("speech-bubble").performClick()
        waitForIdle()
        val atClose = facade.remainingMs(PlayerColor.WHITE)!!
        Thread.sleep(1_500); waitForIdle()
        assertTrue(kotlin.math.abs(atClose - facade.remainingMs(PlayerColor.WHITE)!!) >= 1_000, "AC-PAR-12: the last tap did not close the notice")
    }

    @Test fun `AC-PAR-13 the options menu opens by a short and by a long touch`() = runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
        val facade = newFacade()
        screen(facade)
        onNodeWithContentDescription("Opções da partida").performClick()
        onNodeWithText("Seu jogo").assertExists()
        onNodeWithText("Fechar").performClick()
        waitForIdle()
        onNodeWithText("Seu jogo").assertDoesNotExist()
        onNodeWithContentDescription("Opções da partida").performTouchInput { longClick() }
        onNodeWithText("Seu jogo").assertExists()
    }

    @Test fun `AC-PAR-14 the last tap of the notice does not open the coach lines and the title names the tutor`() = runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
        val facade = newFacade()
        screen(facade)
        readNotice()
        onNodeWithTag("speech-bubble").performClick()
        waitForIdle()
        onNodeWithText("Falas do Raffi").assertDoesNotExist()
        assertEquals(0, onAllNodesWithTextCount("Falas do treinador"), "no lines dialog after the notice")
        // The lines of the coach are still one tap away in the menu, with the name of the tutor of the floor.
        onNodeWithContentDescription("Opções da partida").performClick()
        onNodeWithText("Coach").performClick()
        onNodeWithText("Falas do Raffi").performClick()
        onNodeWithTag("paper-dialog").assertExists()
        onNodeWithText("Falas do Raffi").assertExists()
    }

    @Test fun `AC-LAY-21 Primeira partida keeps a margin to the screen edges in landscape with font 1,3 and the notice waits for it`() = runSkikoComposeUiTest(size = Size(1600f, 720f), density = Density(2f, 1.3f)) {
        val facade = newFacade()
        var intro by mutableStateOf(true)
        screen(facade, { intro }, { intro = false })
        onNodeWithText("Primeira partida").assertExists()
        val card = onNodeWithTag("paper-dialog").fetchSemanticsNode().boundsInWindow
        assertTrue(card.top >= 16f && card.bottom <= 720f - 16f, "AC-LAY-21: the dialog touches the screen edge: $card")
        Thread.sleep(1_200); waitForIdle()
        assertEquals(0, onAllNodesWithTextCount(page1.take(12)), "AC-LAY-21: the notice started to be typed under the dialog")
        onNodeWithText("Começar").performClick()
        waitUntil(timeoutMillis = 10_000L) { onAllNodesWithTextCount(page1) > 0 }
    }
}
