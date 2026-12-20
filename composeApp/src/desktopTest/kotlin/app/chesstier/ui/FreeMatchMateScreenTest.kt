package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.runScreenTest
import app.chesstier.sim.OponenteRoteirizado
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * AC-JOG-15: "quando eu venço uma partida no jogo livre, sem ter selecionado nenhum personagem, ele está travando no final do jogo...
 * nenhuma interação com a tela funciona" (iPhone, TestFlight 111). Posição do print: 26. Qf6+ Ke8, brancas jogam Rg8#.
 * Depois do mate a tela de fim aparece e os botões respondem.
 */
@OptIn(ExperimentalTestApi::class)
class FreeMatchMateScreenTest {
    private val fenBeforeMate = "rn2k3/8/1pp2Q2/p7/4P3/2N1B2P/PPP2P1P/2KR1BR1 w - - 0 27"

    @Test
    fun mateInAFreeMatchWithoutTutorShowsTheEndScreenAndTheButtonsRespond() = runScreenTest {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = OponenteRoteirizado(emptyList()),
            progress = LocalProgressRepository(InMemoryKeyValueStore()),
        )
        runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.NEVER) }
        facade.beginFreeMatch(FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, null, fenBeforeMate))
        setContent { ChessTierTheme(night = false) { PaperBackground { Box { PlayScreen(facade, {}, false, {}, {}) } } } }
        waitUntil(timeoutMillis = 30_000L) { facade.gameActive.value && facade.moves.value.isEmpty() }
        assert(facade.tutorlessGame)
        fun tapSquare(file: Int, rank: Int) = onNodeWithTag("play-board").performTouchInput {
            val c = width / 8f
            click(Offset((file + 0.5f) * c, (8 - rank + 0.5f) * c))
        }
        tapSquare(6, 1); tapSquare(6, 8) // g1 -> g8
        waitUntil(timeoutMillis = 30_000L) { facade.gameOver.value != null }
        assertEquals("1-0", facade.gameOver.value?.result)
        waitUntil(timeoutMillis = 30_000L) { facade.lastReview.value != null }
        // A tela de fim responde: o botão de nova partida está na tela e o toque nele inicia outra partida.
        onNodeWithText("Brancas").assertExists()
        onNodeWithText("Brancas").performClick()
        waitUntil(timeoutMillis = 30_000L) { facade.gameOver.value == null && facade.gameActive.value }
        assertNotNull(facade.userColor.value)
        assertEquals(PlayerColor.WHITE, facade.userColor.value)
    }
}
