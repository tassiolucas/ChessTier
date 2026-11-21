package app.chesstier.lessons

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.lessons.LessonsContent
import kotlin.test.Test

/**
 * #531: after finishing a lesson the list shows "Próxima" on the unlocked row AND rolls to it.
 * Lesson 8 sits below the fold of a 390×700 viewport, so only the scroll makes the badge visible;
 * dropping highlightLabel removes the node, dropping scrollTo leaves it off screen.
 */
@OptIn(ExperimentalTestApi::class)
class LessonsNextHighlightTest {
    @Test
    fun theUnlockedLessonIsLabelledAndScrolledIntoView() = runComposeUiTest {
        setContent {
            ChessTierTheme(night = false) {
                Box(Modifier.size(390.dp, 700.dp)) {
                    LessonsContent(TutorLessons.SARAH, LessonProgress(completed = 7), onOpenStop = {}, onBack = {})
                }
            }
        }
        waitForIdle()
        onNodeWithText("Próxima").assertIsDisplayed()
        onNodeWithText("O peão vira dama").assertIsDisplayed()
    }

    /** #546: the auto-scroll happens once; scrolling by hand afterwards must not be pulled back to the highlight. */
    @Test
    fun manualScrollAfterTheAutoScrollIsNotPulledBack() = manualScrollStaysPut(fontScale = 1f)

    @Test
    fun manualScrollStaysFreeAtFontScale13() = manualScrollStaysPut(fontScale = 1.3f)

    private fun manualScrollStaysPut(fontScale: Float) = runComposeUiTest {
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                ChessTierTheme(night = false) {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        LessonsContent(TutorLessons.SARAH, LessonProgress(completed = 7), onOpenStop = {}, onBack = {})
                    }
                }
            }
        }
        waitForIdle()
        val badge = onNodeWithText("Próxima: Aula 8")
        badge.assertIsDisplayed()
        repeat(4) { onRoot().performMouseInput { scroll(-300f) }; waitForIdle() }
        badge.assertIsNotDisplayed()
    }
}
