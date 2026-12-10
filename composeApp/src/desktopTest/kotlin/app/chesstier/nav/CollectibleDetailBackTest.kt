package app.chesstier.nav

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.journey.Conquest
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.badge.CollectiblesScreen
import app.chesstier.ui.desktopBackHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * AC-TAB-10 / #913: with an insignia's detail open the system Back does what the screen's arrow does (back to the grid),
 * instead of leaving the app. The detail is local state of the Colecionáveis tab, so without its own handler nothing
 * consumed Back at the tab root.
 */
@OptIn(ExperimentalTestApi::class)
class CollectibleDetailBackTest {
    private val journey = JourneyProgress(
        listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(Roster.FLOORS - 2) { FloorProgress.Locked },
        mapOf("sarah" to Conquest("2026-11-16T10:00:00Z", 1180)),
    )
    private val plate = "COLECIONÁVEIS · INSÍGNIA 1 DE 12"

    @Test
    fun `AC-TAB-10 system back on the insignia detail returns to the grid`() = runComposeUiTest {
        desktopBackHandler = null
        setContent { ChessTierTheme(night = false) { CollectiblesScreen(journey) } }
        waitForIdle()
        assertNull(desktopBackHandler, "on the grid Back belongs to the app")
        assertEquals(0, onAllNodesWithText(plate).fetchSemanticsNodes().size)

        onNodeWithText(Roster.all.first().name).performClick()
        waitForIdle()
        assertEquals(1, onAllNodesWithText(plate).fetchSemanticsNodes().size, "the detail did not open")
        val back = assertNotNull(desktopBackHandler, "Back is not handled on the insignia detail (it would close the app)")

        runOnUiThread { back() }
        waitForIdle()
        assertEquals(0, onAllNodesWithText(plate).fetchSemanticsNodes().size, "Back did not close the detail")
        assertNull(desktopBackHandler, "Back stays captured after the detail closed")
    }
}
