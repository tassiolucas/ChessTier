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

/** AC-JOG-05 / AC-JOG-13: "Médio" is the profile's Elo for every profile, Fácil/Difícil ±100 (sheet); #544: the slider is the way to pick another base. */
@OptIn(ExperimentalTestApi::class)
class FreeSetupEloTest {
    private fun startedFrom(playerElo: Int, level: String? = null, act: androidx.compose.ui.test.ComposeUiTest.() -> Unit): FreeMatchSetup? {
        var started: FreeMatchSetup? = null
        runComposeUiTest {

            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground { FreeSetupRoute(BoardPreference(InMemoryKeyValueStore()), null, {}, { started = it }, playerElo) }
                }
            }
            act()
            onNodeWithText("Começar a partida").performClick() // AC-JOG-13: opens the opponent sheet
            level?.let { onNodeWithText(it).performClick() }
            onNodeWithText("Jogar").performClick()
        }
        return started
    }

    @Test
    fun mediumUsesTheProfileEloOfEveryPlayer() {
        // Stockfish reaches the whole scale, so 0 and 600 are not hidden by Maia's 1100 floor.
        for (rating in listOf(0, 600, 1500)) {
            val started = startedFrom(rating) {
                onNodeWithText("Stockfish").performClick()
            }
            assertEquals(rating, started?.elo, "Médio must be the profile Elo ($rating)")
        }
    }

    @Test
    fun otherLevelsAreOneHundredAwayFromTheProfileElo() {
        assertEquals(500, startedFrom(600, "Fácil") { onNodeWithText("Stockfish").performClick() }?.elo)
        assertEquals(700, startedFrom(600, "Difícil") { onNodeWithText("Stockfish").performClick() }?.elo)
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
