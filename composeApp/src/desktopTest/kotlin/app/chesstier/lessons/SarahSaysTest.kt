package app.chesstier.lessons

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.lessons.LessonVoice
import app.chesstier.ui.lessons.LocalLessonVoice
import app.chesstier.ui.lessons.TutorSays
import kotlin.test.Test
import kotlin.test.assertEquals

/** A Sarah nas telas de lição (#623): a fala vai para a fila de voz uma vez por texto, e só quando é para falar. */
@OptIn(ExperimentalTestApi::class)
class SarahSaysTest {
    private fun spoken(vararg texts: Pair<String, Boolean>): List<Pair<String, Boolean>> {
        val said = mutableListOf<Pair<String, Boolean>>()
        runComposeUiTest {
            setContent {
                ChessTierTheme(night = false) {
                    CompositionLocalProvider(LocalLessonVoice provides LessonVoice({ text, aloud -> said += text to aloud }, cue = null, showAllAtOnce = true)) {
                        texts.forEach { (text, speak) -> TutorSays(text, speak = speak) }
                    }
                }
            }
            waitForIdle()
        }
        return said
    }

    @Test fun speaksTheLineOnce() =
        assertEquals(listOf("Hoje vamos ver a torre." to true), spoken("Hoje vamos ver a torre." to true))

    @Test fun screenStateTextGoesThroughTheQueueWithoutVoice() =
        assertEquals(listOf("Sua vez: ache o lance." to false), spoken("Sua vez: ache o lance." to false))

    @Test fun withoutVoiceTheBubbleIsStaticAndNothingIsSpoken() {
        runComposeUiTest {
            setContent { ChessTierTheme(night = false) { TutorSays("Sem voz aqui.") } }
            waitForIdle()
        }
    }
}
