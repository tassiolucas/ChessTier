package app.chesstier.restoration

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.resources.Res
import app.chesstier.resources.fs_done_speech
import app.chesstier.resources.fs_intro_zero_text
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.lessons.ProvideLessonVoice
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * AC-AUL-04 (#938): trocar o tamanho da fonte recria a Activity (a composicao cai e volta do estado salvo; o facade sobrevive).
 * O balao da Sarah tem de continuar na tela, na abertura de Primeiros passos e na tela final.
 */
@OptIn(ExperimentalTestApi::class)
class FirstStepsBubbleRecreationScreenshotTest {
    private val out = File("build/screenshots/first-steps-bubble-recreation").apply { mkdirs() }

    private class Recreation(private val rule: ComposeUiTest) {
        private var registry by mutableStateOf(SaveableStateRegistry(null) { true })
        private var alive by mutableStateOf(true)
        fun setContent(content: @Composable () -> Unit) = rule.setContent {
            if (alive) CompositionLocalProvider(LocalSaveableStateRegistry provides registry, content = content)
        }
        fun recreate() {
            val saved = registry.performSave()
            alive = false
            rule.waitForIdle()
            registry = SaveableStateRegistry(saved) { true }
            alive = true
            rule.waitForIdle()
        }
    }

    private fun ComposeUiTest.shot(name: String) =
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "$name.png"))

    private fun ComposeUiTest.untilShown(facade: TrainingFacade, text: String) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (facade.lessonShown.value != text && System.nanoTime() < deadline) { mainClock.advanceTimeBy(50); Thread.sleep(20) }
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    private fun run(stage: FirstStepsStage, line: StringResource, name: String) = runScreenTest {
        val text = runBlocking { getString(line) }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        val tester = Recreation(this)
        tester.setContent {
            ChessTierTheme(night = false) {
                ProvideLessonVoice(facade, TutorLessons.SARAH) { FirstStepsContent(FirstStepsFlow(stage = stage), {}, {}, {}) }
            }
        }
        untilShown(facade, text)
        assertEquals(text, facade.lessonShown.value, "antes de recriar o balao aparece")
        onNodeWithTag("bubble-text", useUnmergedTree = true).assertExists()
        shot("$name-antes")
        tester.recreate()
        untilShown(facade, text)
        shot("$name-depois")
        assertEquals(text, facade.lessonShown.value, "o balao da Sarah sumiu depois de recriar")
        onNodeWithTag("bubble-text", useUnmergedTree = true).assertExists()
    }

    @Test fun acAul04_theIntroBubbleSurvivesARecreation() = run(FirstStepsStage.INTRO, Res.string.fs_intro_zero_text, "abertura")

    @Test fun acAul04_theFinalScreenBubbleSurvivesARecreation() = run(FirstStepsStage.FINISH, Res.string.fs_done_speech, "final")
}
