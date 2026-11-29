package app.chesstier.badge

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.badge.CollectiblesScreen
import app.chesstier.ui.badge.TutorVideosContent
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-TAB-07 / #532: Colecionáveis > Vídeos é uma tela própria, como a de Tabuleiros: grade com um card por vídeo,
 * "N de M liberados", cadeado e "Libere vencendo X" nos bloqueados; o card solto "Vídeos" sai da tela principal e
 * entra em "Coleções".
 */
@OptIn(ExperimentalTestApi::class)
class TutorVideosScreenTest {
    private val journey = JourneyProgress(listOf(FloorProgress.Won) + List(Roster.FLOORS - 1) { FloorProgress.Locked })
    private val entries = tutorVideoEntries(journey, seen = setOf("sarah"))

    @Test
    fun `AC-TAB-07 videos screen shows N of M released and Libere vencendo for the locked ones`() = runComposeUiTest {
        setContent { ChessTierTheme(night = false) { TutorVideosContent(entries, onPlay = {}, onBack = {}) } }
        onNodeWithText("1 DE 12 LIBERADOS").assertExists()
        val second = Roster.all[1].name
        onNodeWithText("Libere vencendo $second").performScrollTo().assertExists()
        // Only the 11 locked cards carry the "Libere vencendo" line.
        onAllNodesWithText("Libere vencendo", substring = true).assertCountEquals(11)
    }

    @Test
    fun `AC-TAB-07 beaten tutor without film shows Video em breve instead of Libere vencendo (#732)`() = runComposeUiTest {
        val won = JourneyProgress(List(3) { FloorProgress.Won } + List(Roster.FLOORS - 3) { FloorProgress.Locked })
        setContent { ChessTierTheme(night = false) { TutorVideosContent(tutorVideoEntries(won, seen = setOf("sarah")), onPlay = {}, onBack = {}) } }
        onAllNodesWithText("Vídeo em breve").assertCountEquals(2) // floors 2 and 3 beaten, no film
        onAllNodesWithText("Libere vencendo", substring = true).assertCountEquals(9)
    }

    @Test
    fun `AC-TAB-07 tapping a released video plays it and a locked one does nothing`() = runComposeUiTest {
        val played = mutableListOf<String>()
        setContent { ChessTierTheme(night = false) { TutorVideosContent(entries, onPlay = { played += it }, onBack = {}) } }
        onNodeWithContentDescription("Vídeo de Sarah").performClick()
        onNodeWithText("Libere vencendo ${Roster.all[1].name}").performScrollTo().performClick()
        assertEquals(listOf("sarah"), played)
    }

    @Test
    fun `AC-TAB-07 the loose Videos card left the main screen and Videos entered Colecoes`() = runComposeUiTest {
        var opened = 0
        setContent { ChessTierTheme(night = false) { CollectiblesScreen(journey, videosUnlocked = 1, onOpenVideos = { opened++ }) } }
        onAllNodesWithText("Toque para rever").assertCountEquals(0)
        onAllNodesWithText("Ainda não visto").assertCountEquals(0)
        onNodeWithContentDescription("Abrir vídeos dos tutores").performScrollTo().assertExists().performClick()
        assertEquals(1, opened)
        onAllNodesWithText("1 DE 12 ›").assertCountEquals(2) // Tabuleiros (1 beaten) and Vídeos (1 released)
        onNodeWithText("Vídeos", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `AC-TAB-07 the back arrow of the videos screen calls onBack`() = runComposeUiTest {
        var back = 0
        setContent { ChessTierTheme(night = false) { TutorVideosContent(entries, onPlay = {}, onBack = { back++ }) } }
        onNodeWithText("‹").performClick()
        assertEquals(1, back)
    }
}
