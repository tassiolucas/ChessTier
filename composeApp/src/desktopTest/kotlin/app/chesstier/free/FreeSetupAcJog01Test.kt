package app.chesstier.free

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchSetup
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupRoute
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * AC-JOG-01 (docs/aceite/jogo-livre.md): "a tela de configuração tem o Elo, o motor e o tabuleiro (e o relógio), e a
 * partida começa com essas escolhas". É o equivalente desktop do roteiro `.maestro/ac-jog-01.yaml`, que o gate do
 * Android deixou de rodar (docs/qa/gate-android.md): mesmos textos afirmados ("Elo do adversário", "Motor", "Stockfish",
 * "Relógio", "Começar a partida") e a escolha chegando na partida.
 * Limite igual ao do roteiro: o log do motor e do Elo usados não existe (não há linha dedicada), só a partida recebida.
 */
@OptIn(ExperimentalTestApi::class)
class FreeSetupAcJog01Test {
    @Test
    fun setupScreenOffersEloEngineBoardAndClock() = runComposeUiTest {
        setContent { ChessTierTheme(night = false) { PaperBackground { FreeSetupRoute(BoardPreference(InMemoryKeyValueStore()), null, {}, {}, 800) } } }
        onNodeWithText("Motor").assertExists()
        onNodeWithText("Stockfish").assertExists()
        onNodeWithContentDescription("Elo do adversário").assertExists()
        onNodeWithText("Tabuleiro").assertExists()
        onNodeWithText("Relógio").assertExists()
        onNodeWithText("Começar a partida").assertExists()
    }

    @Test
    fun theMatchStartsWithTheChosenEngineEloAndBoard() {
        var started: FreeMatchSetup? = null
        val boards = BoardPreference(InMemoryKeyValueStore())
        runComposeUiTest {
            setContent { ChessTierTheme(night = false) { PaperBackground { FreeSetupRoute(boards, null, {}, { started = it }, 800) } } }
            onNodeWithText("Stockfish").performClick()
            onNodeWithContentDescription("Elo do adversário").performSemanticsAction(SemanticsActions.SetProgress) { it(1200f) }
            onNodeWithText("Começar a partida").performClick()
            onNodeWithText("Jogar").performClick()
        }
        val setup = assertNotNull(started, "a partida não começou")
        assertEquals(EngineKind.STOCKFISH, setup.engine)
        assertEquals(1200, setup.elo)
        assertEquals(boards.selected, setup.board)
    }
}
