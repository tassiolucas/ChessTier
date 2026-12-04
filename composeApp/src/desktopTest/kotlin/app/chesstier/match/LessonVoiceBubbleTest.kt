package app.chesstier.match

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.pack.VoiceAlignment
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonVoice
import app.chesstier.ui.lessons.LocalLessonVoice
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A fala da Sarah na lição 1 (#612): vai para a fila de voz e o balão segue o áudio, em quadros do relógio do Compose. */
@OptIn(ExperimentalTestApi::class)
class LessonVoiceBubbleTest {
    // A abertura do tutorial (AC-TUT-12) é só texto, sem clipe; a fala com voz que o teste acompanha é a do passo do tabuleiro.
    private val intro = "Ele tem sessenta e quatro casas, em oito colunas e oito fileiras. Cada casa tem um nome."

    private fun alignment(): VoiceAlignment {
        val words = intro.split(" ").mapIndexed { i, w -> """{"w":"$w","start":${i * 0.3},"end":${i * 0.3 + 0.25}}""" }
        return VoiceAlignment.parse("""{"words":[${words.joinToString(",")}]}""")!!
    }

    private fun androidx.compose.ui.test.ComposeUiTest.bubbleText(): String {
        fun texts(n: SemanticsNode): List<String> =
            (n.config.getOrNull(SemanticsProperties.Text)?.map { it.text } ?: emptyList()) + n.children.flatMap(::texts)
        return texts(onRoot().fetchSemanticsNode()).filter { intro.startsWith(it.take(3)) && it.length < intro.length + 1 }.maxByOrNull { it.length }.orEmpty()
    }

    @Test
    fun theLessonLineIsSpokenAndTheBubbleFollowsTheAudio() = runComposeUiTest {
        mainClock.autoAdvance = false
        val spoken = mutableListOf<String>()
        var cue by mutableStateOf<SpeechCue?>(null)
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    // O áudio está pronto: a fila já liberou o balão desta fala (#650).
                    CompositionLocalProvider(LocalLessonVoice provides LessonVoice({ text, _ -> spoken += text }, cue, false, shown = intro)) {
                        FirstStepsContent(FirstStepsFlow().start(), {}, {}, {})
                    }
                }
            }
        }
        mainClock.advanceTimeByFrame()
        assertEquals(listOf(intro), spoken, "a fala da Sarah entra na fila de voz uma vez")
        cue = SpeechCue(intro, alignment()) // o áudio começou
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        val early = bubbleText()
        mainClock.advanceTimeBy(1_000)
        val mid = bubbleText()
        assertTrue(mid.length > early.length && mid.length < intro.length, "meio da fala: '$early' -> '$mid'")
        cue = null // o áudio terminou: o texto fica completo
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertEquals(intro, bubbleText())
        assertEquals(1, spoken.size, "a mudança do cue não repete a fala")
    }

    @Test
    fun theBubbleOnlyAppearsOnceItsAudioIsReady() = runComposeUiTest {
        mainClock.autoAdvance = false
        var shown by mutableStateOf<String?>(null)
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    CompositionLocalProvider(LocalLessonVoice provides LessonVoice({ _, _ -> }, null, true, shown = shown)) {
                        FirstStepsContent(FirstStepsFlow().start(), {}, {}, {})
                    }
                }
            }
        }
        mainClock.advanceTimeByFrame()
        assertEquals("", bubbleText(), "sem o áudio pronto o balão não aparece")
        shown = "outra fala" // o áudio de uma fala antiga não libera este balão
        mainClock.advanceTimeByFrame()
        assertEquals("", bubbleText())
        shown = intro
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertEquals(intro, bubbleText())
    }
}
