package app.chesstier.nav

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import app.chesstier.runScreenTest
import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.ui.ChessTierApp
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.academy.WELCOME_SCROLL_TAG
import app.chesstier.ui.desktopBackHandler
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * AC-ACA-05 / #717: with the Academia welcome pop-up open, the system Back closes the pop-up (like tapping "Entendi" or the
 * scrim) instead of leaving the app; with it closed, Back on the Academia root goes to the Início (AC-JOG-17, #958), where it is not captured (the system leaves the app).
 */
@OptIn(ExperimentalTestApi::class)
class AcademyWelcomeBackTest {
    @Test
    fun backClosesTheWelcomePopupInsteadOfLeavingTheApp() = runScreenTest {
        desktopBackHandler = null
        val facade = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false))
        setContent { ChessTierApp(facade, initialStack = BackStack().selectTab(Destination.Academy), introEnabled = false) }
        waitForIdle()
        onNodeWithTag(WELCOME_SCROLL_TAG, useUnmergedTree = true).assertExists()
        val back = assertNotNull(desktopBackHandler, "Back is not handled while the welcome pop-up is open (it would leave the app)")

        runOnUiThread { back() }
        waitForIdle()
        onNodeWithTag(WELCOME_SCROLL_TAG, useUnmergedTree = true).assertDoesNotExist()
        // AC-JOG-17 (#958): the pop-up closes first; a second Back leaves the Academia tab for the Início, and only there the system takes over.
        val backToHome = assertNotNull(desktopBackHandler, "Back on the Academia root must go to the Início, not leave the app")
        runOnUiThread { backToHome() }
        waitForIdle()
        assertNull(desktopBackHandler, "Back is not captured on the Início")
    }
}
