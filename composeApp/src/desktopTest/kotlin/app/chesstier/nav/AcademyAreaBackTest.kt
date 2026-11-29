package app.chesstier.nav

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.academy.middlegame.MiddlegameProgressStore
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.resources.Res
import app.chesstier.resources.academy_endgames_play_title
import app.chesstier.resources.academy_middlegame_subtitle
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.academy.LocalMiddlegameProgress
import app.chesstier.ui.academy.MiddlegameRoute
import app.chesstier.ui.academy.endgames.EndgamesRoute
import app.chesstier.ui.desktopBackHandler
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * AC-ACA-17 / #735: in the Meio de jogo and Finais areas the system Back walks the same steps as the screen's arrow
 * (lesson "ficha" -> list -> Academia). Without a handler in the route, Back skipped the ficha and the list and went
 * straight to the Academia.
 */
@OptIn(ExperimentalTestApi::class)
class AcademyAreaBackTest {
    @Test
    fun endgamesBackGoesFromTheLessonToTheListBeforeLeaving() = runComposeUiTest {
        desktopBackHandler = null
        val listMarker = runBlocking { getString(Res.string.academy_endgames_play_title) }
        var left = 0
        setContent { ChessTierTheme(night = false) { EndgamesRoute(itemId = EndgameCatalog.lessons.first().id, onBack = { left++ }) } }
        waitForIdle()
        assertEquals(0, onAllNodesWithText(listMarker).fetchSemanticsNodes().size, "the lesson is open")
        val back = assertNotNull(desktopBackHandler, "Back is not handled on the lesson (it would leave the area)")

        runOnUiThread { back() }
        waitForIdle()
        assertEquals(1, onAllNodesWithText(listMarker).fetchSemanticsNodes().size, "Back did not return to the list")
        assertEquals(0, left, "Back left the area instead of stopping on the list")
        assertNull(desktopBackHandler, "on the list Back belongs to the app navigation")
    }

    @Test
    fun middlegameBackGoesFromTheLessonToTheListBeforeLeaving() = runComposeUiTest {
        desktopBackHandler = null
        val listMarker = runBlocking { getString(Res.string.academy_middlegame_subtitle) }
        val progress = MiddlegameProgressStore(InMemoryKeyValueStore())
        var left = 0
        setContent {
            ChessTierTheme(night = false) {
                CompositionLocalProvider(LocalMiddlegameProgress provides progress) {
                    MiddlegameRoute(itemId = MiddlegameCatalog.lessons.first().id, onBack = { left++ })
                }
            }
        }
        waitForIdle()
        assertEquals(0, onAllNodesWithText(listMarker).fetchSemanticsNodes().size, "the lesson is open")
        val back = assertNotNull(desktopBackHandler, "Back is not handled on the lesson (it would leave the area)")

        runOnUiThread { back() }
        waitForIdle()
        assertEquals(1, onAllNodesWithText(listMarker).fetchSemanticsNodes().size, "Back did not return to the list")
        assertEquals(0, left, "Back left the area instead of stopping on the list")
        assertNull(desktopBackHandler, "on the list Back belongs to the app navigation")
    }
}
