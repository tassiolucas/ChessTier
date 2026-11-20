package app.chesstier.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.platform.testTag
import kotlin.test.Test

/**
 * #478: the real 1.2 s pause, driven by the test clock. "Próxima posição" must not exist before
 * [SolveTiming.PAUSE_MS] has elapsed and must exist right after. Pause 0 (the mutation) fails the "before" checks.
 */
@OptIn(ExperimentalTestApi::class)
class SolvePauseClockTest {
    @Composable
    private fun Harness(solved: Boolean, reduceMotion: Boolean = false) {
        CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
            val phase = rememberSolvePhase(solved, "pos-1")
            if (phase == SolvePhase.READY) Text("Próxima posição", Modifier.testTag("next"))
        }
    }

    @Test
    fun nextButtonAppearsOnlyAfterThePause() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Harness(solved = true) }
        onNodeWithTag("next").assertDoesNotExist()
        mainClock.advanceTimeBy(SolveTiming.PAUSE_MS - 100)
        onNodeWithTag("next").assertDoesNotExist()
        mainClock.advanceTimeBy(100 + 50)
        waitForIdle()
        onNodeWithTag("next").assertExists()
    }

    @Test
    fun unsolvedNeverShowsNext() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Harness(solved = false) }
        mainClock.advanceTimeBy(SolveTiming.PAUSE_MS * 3)
        onNodeWithTag("next").assertDoesNotExist()
    }

    @Test
    fun reduceMotionShowsNextWithoutWaiting() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Harness(solved = true, reduceMotion = true) }
        mainClock.advanceTimeBy(16)
        onNodeWithTag("next").assertExists()
    }
}
