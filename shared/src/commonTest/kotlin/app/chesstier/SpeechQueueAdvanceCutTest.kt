package app.chesstier

import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-VOZ-18 (#950): ao avançar de passo a fala atual para na hora e a nova começa já, sem esperar a anterior nem acumular atraso. */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueueAdvanceCutTest {
    @Test
    fun `AC-VOZ-18 avancar corta a fala atual e a proxima toca na hora, passo apos passo`() = runTest {
        val events = mutableListOf<String>()
        var job: Job? = null
        val engine = object : SpeechEngine {
            override val available = true
            override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.READY
            override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
                events += "play@${testScheduler.currentTime}:$text"
                job = backgroundScope.launch { delay(5_000); events += "end:$text"; onDone() }
            }
            override fun stop() { job?.cancel(); events += "stop@${testScheduler.currentTime}" }
        }
        val q = SpeechQueue(engine, backgroundScope, coverage = VoiceCoverage { })
        q.speak("Passo 1", owner = "sarah", follow = true) { }
        runCurrent()
        for (n in 2..4) {
            advanceTimeBy(1_000); runCurrent() // a pessoa toca Continuar 1 s depois (a fala dura 5 s)
            q.discard() // o que o Continuar faz (LessonVoice.cut)
            q.speak("Passo $n", owner = "sarah", follow = true) { }
            runCurrent()
        }
        val at = testScheduler.currentTime
        assertEquals(3_000, at)
        assertEquals("play@3000:Passo 4", events.last { it.startsWith("play") }, "o passo 4 toca no toque, sem atraso acumulado: $events")
        assertEquals(0, events.count { it.startsWith("end") }, "nenhuma fala velha tocou até o fim depois do corte: $events")
    }
}
