package app.chesstier.lessons

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.StarRun
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonVoice
import app.chesstier.ui.lessons.LocalLessonVoice
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * #658: a Sarah só fala o balão que está na tela. As variantes que o #519 compõe só para medir o layout
 * (desafio, dica, "fim do desafio"…) nunca entram na fila de voz.
 */
@OptIn(ExperimentalTestApi::class)
class FirstStepsOnlyVisibleSpeechTest {
    private fun androidx.compose.ui.test.ComposeUiTest.spokenOn(flow: FirstStepsFlow): List<String> {
        val spoken = mutableListOf<String>()
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    CompositionLocalProvider(LocalLessonVoice provides LessonVoice({ text, _ -> spoken += text }, null, false)) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(360.dp, 780.dp)) { FirstStepsContent(flow, {}, {}, {}) } // portrait: the layout with the measured states (#519)
                    }
                }
            }
        }
        waitForIdle()
        return spoken.toList()
    }

    @Test fun theRookChallengeSpeaksOnlyItsOwnLine() = runComposeUiTest {
        val spoken = spokenOn(FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, run = StarRun.demo(FirstPiece.ROOK)))
        assertEquals(1, spoken.size, "só o balão visível fala: $spoken")
    }

    @Test fun thePieceStepSpeaksOnlyItsOwnLine() = runComposeUiTest {
        val spoken = spokenOn(FirstStepsFlow(stage = FirstStepsStage.PIECE, run = StarRun.demo(FirstPiece.ROOK)))
        assertEquals(1, spoken.size, "só o balão visível fala: $spoken")
    }

    @Test fun theCaptureStepSpeaksOnlyItsOwnLine() = runComposeUiTest {
        val spoken = spokenOn(FirstStepsFlow(stage = FirstStepsStage.CAPTURE))
        assertEquals(1, spoken.size, "só o balão visível fala: $spoken")
    }

    @Test fun theSetupStepSpeaksOnlyItsOwnLine() = runComposeUiTest {
        val spoken = spokenOn(FirstStepsFlow(stage = FirstStepsStage.START_POSITION))
        assertEquals(1, spoken.size, "só o balão visível fala: $spoken")
    }
}
