package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.lessons.LessonMatchUi
import app.chesstier.ui.lessons.ResidentHeader
import kotlin.test.Test
import kotlin.test.assertTrue

/** #583, AC-AUL-39 / AC-AUL-23: o cabeçalho da lição mostra o placeholder do tutor sem arte e a arte do tutor com arte. */
@OptIn(ExperimentalTestApi::class)
class LessonHeaderPlaceholderTest {
    private fun ui(name: String) = LessonMatchUi(name, 900, "AULA", "fala", "sua vez", "1", "10:00", "10:00")

    @Test fun ac_aul_39_tutorWithoutArtShowsThePlaceholderInTheLessonHeader() = runComposeUiTest {
        setContent { ChessTierTheme { ResidentHeader(ui("Carol")) } }
        onNodeWithTag("tutor-placeholder-carol").assertExists()
    }

    @Test fun ac_aul_23_tutorWithArtShowsNoPlaceholderInTheLessonHeader() = runComposeUiTest {
        setContent { ChessTierTheme { ResidentHeader(ui("Raffi")) } }
        assertTrue(onAllNodesWithTagCount("tutor-placeholder-raffi") == 0, "Raffi has art, so no placeholder")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTagCount(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size
}
