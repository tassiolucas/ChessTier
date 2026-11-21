package app.chesstier.free

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.game.FreeMatchSetup
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupRoute
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertEquals

/** #545: "No meu nível" is the profile's Elo for every profile; #544: the slider is the way to pick another one. */
@OptIn(ExperimentalTestApi::class)
class FreeSetupEloTest {
    private fun startedFrom(playerElo: Int, act: androidx.compose.ui.test.ComposeUiTest.() -> Unit): FreeMatchSetup? {
        var started: FreeMatchSetup? = null
        runComposeUiTest {

            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground { FreeSetupRoute(BoardPreference(InMemoryKeyValueStore()), null, {}, { started = it }, playerElo) }
                }
            }
            act()
            onNodeWithText("Começar a partida").performClick()
        }
        return started
    }

    @Test
    fun noMeuNivelUsesTheProfileEloOfEveryPlayer() {
        // Stockfish reaches the whole scale, so 0 and 600 are not hidden by Maia's 1100 floor.
        for (rating in listOf(0, 600, 1500)) {
            val started = startedFrom(rating) {
                onNodeWithText("Stockfish").performClick()
                onNodeWithText("Um pouco mais fácil").performClick()
                onNodeWithText("No meu nível").performClick()
            }
            assertEquals(rating, started?.elo, "No meu nível must be the profile Elo ($rating)")
        }
    }

    @Test
    fun otherLevelsAreOneHundredAwayFromTheProfileElo() {
        assertEquals(500, startedFrom(600) { onNodeWithText("Stockfish").performClick(); onNodeWithText("Um pouco mais fácil").performClick() }?.elo)
        assertEquals(700, startedFrom(600) { onNodeWithText("Stockfish").performClick(); onNodeWithText("Um pouco mais difícil").performClick() }?.elo)
    }

    @Test
    fun sliderValueReachesTheMatchSnappedToFifty() {
        val started = startedFrom(600) {
            onNodeWithText("Stockfish").performClick()
            onNodeWithContentDescription("Elo do adversário").performSemanticsAction(SemanticsActions.SetProgress) { it(1623f) }
        }
        assertEquals(1600, started?.elo)
    }
}
