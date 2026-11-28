package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.FIRST_STEPS_CARD_TAG
import app.chesstier.ui.lessons.LessonsContent
import app.chesstier.ui.opensFirstSteps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** #527: first entry goes to Primeiros passos; the card shows ✓ once done. */
@OptIn(ExperimentalTestApi::class)
class FirstStepsEntryTest {
    @Test
    fun theFirstEntryOnSarahsTrailOpensFirstSteps() {
        assertTrue(opensFirstSteps(TutorLessons.SARAH, firstStepsDone = false, devMode = false))
    }

    @Test
    fun onceDoneOrInDevModeTheLessonsOpenDirectly() {
        assertFalse(opensFirstSteps(TutorLessons.SARAH, firstStepsDone = true, devMode = false))
        assertFalse(opensFirstSteps(TutorLessons.SARAH, firstStepsDone = false, devMode = true))
    }

    @Test
    fun theCardShowsTheDoneMarkOnlyAfterFirstSteps() = runComposeUiTest {
        var progress = LessonProgress()
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonsContent(TutorLessons.SARAH, progress, {}, {}, onOpenFirstSteps = {}) } } }
        waitForIdle()
        assertEquals(false, progress.firstStepsDone)
        onNodeWithTag(FIRST_STEPS_CARD_TAG).assert(hasText("★", substring = true))
    }

    @Test
    fun theCardShowsTheCheckWhenFirstStepsIsDone() = runComposeUiTest {
        val progress = LessonProgress(firstSteps = true)
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonsContent(TutorLessons.SARAH, progress, {}, {}, onOpenFirstSteps = {}) } } }
        waitForIdle()
        onNodeWithTag(FIRST_STEPS_CARD_TAG).assert(hasText("✓", substring = true))
    }
}
