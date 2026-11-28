package app.chesstier.match

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.pack.VoiceAlignment
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.TypingSpeechBubble
import app.chesstier.ui.kit.TypewriterState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * Balão sincronizado com a voz da Sarah (#612), em quadros do relógio do Compose (`mainClock`), sem dormir:
 * cada quadro avança o tempo do áudio e o texto revela as palavras pelos tempos do alinhamento.
 * O alinhamento é o da fala real `TATICA.garfo.1` (só palavras e tempos, sem áudio).
 */
@OptIn(ExperimentalTestApi::class)
class SyncedBubbleScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val raw = "Isso é um [[garfo]]: uma peça só ataca duas. Eu salvo uma e você leva a outra."
    private val spoken = "Isso é um garfo: uma peça só ataca duas. Eu salvo uma e você leva a outra."
    private val alignment = VoiceAlignment.parse(ALIGNMENT)!!

    private fun androidx.compose.ui.test.ComposeUiTest.print(name: String) {
        val image = onRoot().captureToImage()
        out.resolve("$name.png").writeBytes((org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG) ?: error("PNG")).bytes)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.bubble(cue: () -> SpeechCue?, all: Boolean = false) = setContent {
        ChessTierTheme(night = false) {
            PaperBackground {
                Box(Modifier.fillMaxWidth().padding(16.dp)) { TypingSpeechBubble(listOf(raw), cue = cue(), showAllAtOnce = all) }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.shown() =
        onRoot().fetchSemanticsNode().let { n ->
            // O texto do balão é o Text mais longo da árvore.
            fun texts(node: androidx.compose.ui.semantics.SemanticsNode): List<String> =
                (node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.map { it.text } ?: emptyList()) + node.children.flatMap(::texts)
            texts(n).maxByOrNull { it.length }.orEmpty()
        }

    @Test
    fun theBubbleRevealsWordByWordFollowingTheAudioClock() = runComposeUiTest {
        mainClock.autoAdvance = false
        var cue by mutableStateOf<SpeechCue?>(SpeechCue(spoken, alignment))
        bubble({ cue })
        mainClock.advanceTimeByFrame()
        // t=0: a primeira palavra só começa aos 80 ms.
        assertEquals("", shown())
        print("synced-bubble-0000ms")
        mainClock.advanceTimeBy(100)
        assertEquals("Isso", shown())
        mainClock.advanceTimeBy(300) // ~400 ms: "um" começou
        assertEquals("Isso é um", shown())
        print("synced-bubble-0400ms")
        mainClock.advanceTimeBy(500) // ~900 ms: "garfo:" (começou aos 760) já aparece inteira
        assertEquals("Isso é um garfo:", shown())
        print("synced-bubble-0900ms")
        mainClock.advanceTimeBy(2000) // ~2,9 s: até "ataca" (2,24); "duas." só aos 2,76
        assertTrue(shown().startsWith("Isso é um garfo: uma peça só ataca duas."), shown())
        print("synced-bubble-2900ms")
        mainClock.advanceTimeBy(2800) // ~5,7 s: tudo
        assertEquals(spoken, shown())
        print("synced-bubble-5700ms")
    }

    @Test
    fun theTypewriterDoesNotRaceAheadOfTheVoice() = runComposeUiTest {
        mainClock.autoAdvance = false
        bubble({ SpeechCue(spoken, alignment) })
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(1000)
        // A 40 caracteres por segundo, a digitação normal já teria 40 letras; a voz está em "garfo:".
        assertEquals("Isso é um garfo:", shown())
    }

    @Test
    fun theWholeTextAppearsWhenTheVoiceEndsEarly() = runComposeUiTest {
        mainClock.autoAdvance = false
        var cue by mutableStateOf<SpeechCue?>(SpeechCue(spoken, alignment))
        bubble({ cue })
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(500)
        cue = null // áudio cortado ou terminado
        mainClock.advanceTimeBy(100)
        assertEquals(spoken, shown())
    }

    @Test
    fun accessibilityOptionShowsEverythingAtOnceEvenWithVoice() = runComposeUiTest {
        mainClock.autoAdvance = false
        bubble({ SpeechCue(spoken, alignment) }, all = true)
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(50)
        assertEquals(spoken, shown())
        print("synced-bubble-show-all")
    }

    @Test
    fun aCueForAnotherTextDoesNotDriveTheBubble() = runComposeUiTest {
        mainClock.autoAdvance = false
        bubble({ SpeechCue("Outra fala completamente diferente.", alignment) })
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(500)
        // Sem sincronia: vale a digitação normal (40 caracteres por segundo, ~20 em 500 ms).
        val n = shown().length
        assertTrue(n in 10..30, "digitação normal esperada, veio $n letras: '${shown()}'")
    }

    @Test
    fun withoutAnAlignmentTheNormalTypewriterRuns() = runComposeUiTest {
        mainClock.autoAdvance = false
        bubble({ SpeechCue(spoken, null) })
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(500)
        assertTrue(shown().length in 10..30, shown())
    }

    @Test
    fun revealToIsExactAndClamped() {
        val s = TypewriterState.of("Olá mundo")
        assertEquals("Olá", s.revealTo(3).visibleText)
        assertEquals("Olá mundo", s.revealTo(99).visibleText)
        assertEquals("", s.revealTo(5).revealTo(-1).visibleText)
        assertNotNull(s)
    }

    private companion object {
        const val ALIGNMENT = """{"words": [{"w": "Isso", "start": 0.08, "end": 0.28}, {"w": "é", "start": 0.32, "end": 0.36}, {"w": "um", "start": 0.4, "end": 0.56}, {"w": "garfo:", "start": 0.76, "end": 1.4}, {"w": "uma", "start": 1.44, "end": 1.68}, {"w": "peça", "start": 1.8, "end": 2.08}, {"w": "só", "start": 2.107, "end": 2.16}, {"w": "ataca", "start": 2.24, "end": 2.64}, {"w": "duas.", "start": 2.76, "end": 3.413}, {"w": "Eu", "start": 3.467, "end": 3.52}, {"w": "salvo", "start": 3.64, "end": 3.92}, {"w": "uma", "start": 4.0, "end": 4.4}, {"w": "e", "start": 4.44, "end": 4.48}, {"w": "você", "start": 4.52, "end": 4.72}, {"w": "leva", "start": 4.8, "end": 4.96}, {"w": "a", "start": 5.0, "end": 5.04}, {"w": "outra.", "start": 5.12, "end": 5.68}]}"""
    }
}
