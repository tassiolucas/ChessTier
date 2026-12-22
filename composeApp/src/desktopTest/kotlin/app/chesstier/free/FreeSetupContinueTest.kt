package app.chesstier.free

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupRoute
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-JOG-17 (#958): com partida salva a preparação oferece "Continuar partida" e "Nova partida"; sem ela, só "Começar a partida". */
@OptIn(ExperimentalTestApi::class)
class FreeSetupContinueTest {
    @Test
    fun `AC-JOG-17 com partida salva a preparacao oferece Continuar e Nova partida`() = runScreenTest {
        var continued = 0
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { FreeSetupRoute(BoardPreference(InMemoryKeyValueStore()), null, {}, {}, 800, onContinue = { continued++ }) }
            }
        }
        onNodeWithText("Nova partida").assertExists()
        onNodeWithText("Começar a partida").assertDoesNotExist()
        onNodeWithText("Continuar partida").performClick()
        assertEquals(1, continued)
    }

    @Test
    fun `AC-JOG-17 sem partida salva so ha Comecar a partida`() = runScreenTest {
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { FreeSetupRoute(BoardPreference(InMemoryKeyValueStore()), null, {}, {}, 800) }
            }
        }
        onNodeWithText("Começar a partida").assertExists()
        onNodeWithText("Continuar partida").assertDoesNotExist()
    }
}
