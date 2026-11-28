package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.lessons.LessonsContent
import kotlin.test.Test

/** #548: the last card of the list is "Desafio da Sarah" / "Desafio do Raffi"; the old "Dia da prova" is gone. */
@OptIn(ExperimentalTestApi::class)
class ChallengeCardScreenTest {
    @Test
    fun sarahAndRaffiLastCards() = runComposeUiTest {
        val trail = TutorLessons.SARAH
        setContent { ChessTierTheme(night = false) { LessonsContent(trail, LessonProgress(), {}, {}) } }
        onNodeWithText("Desafio da Sarah").assertIsDisplayed()
    }

    @Test
    fun raffi() = runComposeUiTest {
        setContent { ChessTierTheme(night = false) { LessonsContent(TutorLessons.RAFFI, LessonProgress(), {}, {}) } }
        onNodeWithText("Desafio do Raffi").assertIsDisplayed()
    }
}
