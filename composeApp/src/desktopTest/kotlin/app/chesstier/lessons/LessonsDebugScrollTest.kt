package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.qa.DebugListScroll
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.FIRST_STEPS_CARD_TAG
import app.chesstier.ui.lessons.LessonsContent
import kotlin.test.Test
import kotlin.test.assertFailsWith

/**
 * AC-LAY-01 (docs/aceite/layout.md), QA #782 (`paisagem-fonte13`): com `completed=3` a lista de 15 lições abre rolada até a lição 4 e o cabeçalho
 * sai da tela; em paisagem com fonte 1,3 o roteiro rolava a lista inteira por swipes e falhava sob carga. O atalho `lessons/trail?scroll=top|bottom`
 * abre a lista já numa ponta: o cabeçalho ("ANDAR 1 · ELO 0–400") ou o cartão "Primeiros passos", sem nenhum swipe.
 */
@OptIn(ExperimentalTestApi::class)
class LessonsDebugScrollTest {
    private val header = "ANDAR 1 · ELO 0–400"
    private val progress = LessonProgress(completed = 3, firstSteps = true)

    private fun open(startAt: DebugListScroll?, progress: LessonProgress = this.progress, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { LessonsContent(TutorLessons.SARAH, progress, {}, {}, onOpenFirstSteps = {}, startAt = startAt) }
            }
        }
        waitForIdle()
        check()
    }

    @Test
    fun withoutTheShortcutTheListOpensOnTheNextLessonAndTheHeaderIsOffScreen() = open(null) {
        assertFailsWith<AssertionError>("o cabeçalho sai da tela: é a origem da falha do roteiro") { onNodeWithText(header).assertIsDisplayed() }
    }

    @Test
    fun scrollTopOpensTheListWithTheHeaderOnScreen() = open(DebugListScroll.TOP) {
        onNodeWithText(header).assertIsDisplayed()
    }

    @Test
    fun scrollBottomOpensTheListWithTheFirstStepsCardOnScreen() = open(DebugListScroll.BOTTOM, LessonProgress(completed = 14, firstSteps = true)) {
        onNodeWithTag(FIRST_STEPS_CARD_TAG).assertIsDisplayed()
    }

    @Test
    fun withoutTheShortcutTheListOpensOnTheLastLessonAndTheFirstStepsCardIsOffScreen() = open(null, LessonProgress(completed = 14, firstSteps = true)) {
        assertFailsWith<AssertionError> { onNodeWithTag(FIRST_STEPS_CARD_TAG).assertIsDisplayed() }
    }
}
