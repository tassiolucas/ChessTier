package app.chesstier.lessons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonVoice
import app.chesstier.ui.lessons.LocalLessonVoice
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-18 (#950): "O áudio tá ficando atrasado! Precisa sincronizar e parar quando ir ao próximo!"
 * Em Primeiros passos, Continuar/Começar do zero corta a fala que toca ANTES de a fala do passo novo entrar na fila.
 */
@OptIn(ExperimentalTestApi::class)
class FirstStepsCutsSpeechOnAdvanceTest {
    @Test fun `AC-VOZ-18 avancar de passo corta a fala atual antes da fala do passo novo`() = runScreenTest {
        val events = mutableListOf<String>()
        var flow by mutableStateOf(FirstStepsFlow())
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    CompositionLocalProvider(LocalLessonVoice provides LessonVoice({ text, _ -> events += "fala:${text.take(12)}" }, null, false, cut = { events += "corta" })) {
                        Box(Modifier.size(360.dp, 780.dp)) { FirstStepsContent(flow, { flow = it }, {}, {}) }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(listOf("fala:Aqui eu te e"), events, "abertura fala uma vez, sem cortar nada")

        onNodeWithText("Começar do zero").performClick()
        waitForIdle()
        assertEquals("corta", events[1], "a fala da abertura para na hora: $events")
        assertTrue(events.size == 3 && events[2].startsWith("fala:"), "só depois entra a fala do passo 1: $events")

        onNodeWithText("Continuar").performClick()
        waitForIdle()
        assertEquals("corta", events[3], "a fala do passo 1 para ao ir ao passo 2: $events")
        assertTrue(events.size == 5 && events[4].startsWith("fala:"), "a fala do passo 2 entra depois do corte: $events")
    }
}
