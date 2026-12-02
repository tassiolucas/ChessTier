package app.chesstier.free

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchSetup
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupRoute
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-JOG-13 (#790 fase 2): "Começar a partida" abre a bottom sheet de adversário e dificuldade; a partida só começa ao confirmar. */
@OptIn(ExperimentalTestApi::class)
class FreeOpponentSheetTest {
    private fun androidx.compose.ui.test.ComposeUiTest.open(presented: List<String>, started: MutableList<FreeMatchSetup>) {
        setContent {
            ChessTierTheme {
                PaperBackground { FreeSetupRoute(BoardPreference(app.chesstier.data.InMemoryKeyValueStore()), null, {}, { started += it }, playerElo = 1500, presentedTutors = presented) }
            }
        }
        onNodeWithText("Começar a partida").performClick()
    }

    @Test fun startOnlyOpensTheSheetAndOffersTheEngineAndOnlyPresentedTutors() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        assertEquals(0, started.size)
        onNodeWithText("Motor de xadrez").assertExists()
        onNodeWithText("Sarah").assertExists()
        onNodeWithText("Raffi").assertDoesNotExist()
        onNodeWithText("Fácil").assertExists()
        onNodeWithText("Médio").assertExists()
        onNodeWithText("Difícil").assertExists()
        onNodeWithText("Um pouco mais fácil").assertDoesNotExist()
        onNodeWithText("No meu nível").assertDoesNotExist()
    }

    @Test fun engineIsTheDefaultAndMediumKeepsThePlayersElo() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        onNodeWithText("Jogar").performClick()
        val setup = started.single()
        assertNull(setup.tutorId)
        assertEquals(1500, setup.elo)
    }

    @Test fun tutorPlaysAtItsFixedEloPlusTheDifficulty() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        onNodeWithText("Sarah").performClick()
        onNodeWithText("Difícil").performClick()
        onNodeWithText("Jogar").performClick()
        val setup = started.single()
        assertEquals("sarah", setup.tutorId)
        assertEquals(EngineKind.STOCKFISH, setup.engine)
        assertEquals(300, setup.elo) // Sarah: faixa 0-400 = 200 fixo, Difícil +100
    }
}
