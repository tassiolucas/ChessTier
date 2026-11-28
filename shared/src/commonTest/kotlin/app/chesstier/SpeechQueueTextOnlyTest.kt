package app.chesstier

import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceCoverage
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #650: balão só de texto, voz desligada e app em segundo plano também passam pela fila e entram na cobertura (miss). */
class SpeechQueueTextOnlyTest {
    private class Engine : SpeechEngine {
        override val available = true
        val spoken = mutableListOf<String>()
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text }
        override fun stop() {}
    }

    private fun queue(log: MutableList<String>, engine: Engine = Engine()) =
        SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined), coverage = VoiceCoverage { log += it })

    @Test fun textOnlyBalloonIsShownNowAndCountedAsMiss() {
        val log = mutableListOf<String>()
        val engine = Engine()
        var shown = 0
        queue(log, engine).showText("O adversário jogou…", "sarah") { shown++ }
        assertEquals(1, shown)
        assertTrue(engine.spoken.isEmpty(), "texto de estado não fala")
        assertEquals(listOf("balão sarah sem áudio [O adversário jogou…] 0/1"), log)
    }

    @Test fun mutedAndBackgroundBalloonsAreStillRecorded() {
        val log = mutableListOf<String>()
        val q = queue(log)
        q.setMuted(true)
        q.speak("Sua vez.", owner = "sarah")
        q.setMuted(false)
        q.setForeground(false)
        q.speak("Seu objetivo é dar mate.", owner = "sarah")
        assertEquals(2, log.size, log.toString())
        assertTrue(log.all { "sem áudio" in it })
    }

    @Test fun leavingTheScreenPrintsTheSummary() {
        val log = mutableListOf<String>()
        val q = queue(log)
        q.showText("Hoje vamos ver a torre.", "sarah")
        q.endSession("partida")
        assertTrue(log.last().startsWith("cobertura da sessão (partida): sarah 0/1"), log.toString())
    }
}
