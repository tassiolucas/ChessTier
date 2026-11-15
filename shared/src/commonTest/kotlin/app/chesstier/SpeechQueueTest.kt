package app.chesstier

import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechPriority
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.cleanForSpeech
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Motor falso: registra o que foi dito e só termina a fala quando o teste manda. */
private class FakeEngine(override var available: Boolean = true) : SpeechEngine {
    val spoken = mutableListOf<String>()
    val voices = mutableListOf<VoiceSpec>()
    var stops = 0
    private var done: (() -> Unit)? = null

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        spoken += text
        voices += voice
        done = onDone
    }

    override fun stop() {
        stops++
        done = null
    }

    /** A fala atual terminou. */
    fun finish() {
        val d = done
        done = null
        d?.invoke()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueueTest {
    private fun TestScope.queue(engine: SpeechEngine) = SpeechQueue(engine, backgroundScope)

    @Test
    fun reportsWhenEngineHasNoVoice() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine(available = true)
        val q = queue(engine)
        assertTrue(q.available)
        engine.available = false
        assertFalse(q.available)
    }

    @Test
    fun speaksCleanTextAndTracksSpeaking() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        assertFalse(q.speaking.value)
        q.speak("Bom lance!")
        assertEquals(listOf("Bom lance!"), engine.spoken)
        assertTrue(q.speaking.value)
        engine.finish()
        assertFalse(q.speaking.value)
    }

    @Test
    fun higherPriorityInterruptsCurrent() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Comentário de rotina", SpeechPriority.NORMAL)
        q.speak("Cuidado, você perdeu a dama!", SpeechPriority.HIGH)
        assertEquals(listOf("Comentário de rotina", "Cuidado, você perdeu a dama!"), engine.spoken)
        assertTrue(q.speaking.value)
        // O aviso da fala cortada, se vier, não encerra a nova.
        engine.finish()
        assertFalse(q.speaking.value)
    }

    @Test
    fun lowerOrEqualPriorityWaitsForItsTurn() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Primeira", SpeechPriority.NORMAL)
        q.speak("Segunda", SpeechPriority.NORMAL)
        q.speak("Terceira", SpeechPriority.LOW)
        assertEquals(listOf("Primeira"), engine.spoken)
        engine.finish()
        assertEquals(listOf("Primeira", "Segunda"), engine.spoken)
        engine.finish()
        assertEquals(listOf("Primeira", "Segunda", "Terceira"), engine.spoken)
        engine.finish()
        assertFalse(q.speaking.value)
    }

    @Test
    fun staleRoutineSpeechIsDropped() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Em andamento", SpeechPriority.NORMAL)
        // Fila curta: só as duas mais recentes esperam.
        q.speak("Antiga 1", SpeechPriority.NORMAL)
        q.speak("Antiga 2", SpeechPriority.NORMAL)
        q.speak("Recente", SpeechPriority.NORMAL)
        engine.finish()
        engine.finish()
        engine.finish()
        assertEquals(listOf("Em andamento", "Antiga 2", "Recente"), engine.spoken)
    }

    @Test
    fun highPriorityDiscardsWaitingRoutine() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Em andamento", SpeechPriority.NORMAL)
        q.speak("Esperando", SpeechPriority.NORMAL)
        q.speak("Fim de partida", SpeechPriority.HIGH)
        engine.finish()
        assertEquals(listOf("Em andamento", "Fim de partida"), engine.spoken)
        assertFalse(q.speaking.value)
    }

    @Test
    fun mutedDoesNotSpeakAndSilencesCurrent() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Falando")
        q.speak("Esperando")
        q.setMuted(true)
        assertTrue(q.muted.value)
        assertFalse(q.speaking.value)
        assertEquals(1, engine.stops)
        q.speak("Não deve falar")
        assertEquals(listOf("Falando"), engine.spoken)
        q.setMuted(false)
        q.speak("Voltei")
        assertEquals(listOf("Falando", "Voltei"), engine.spoken)
        assertTrue(q.speaking.value)
    }

    @Test
    fun unavailableEngineNeverSpeaks() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine(available = false)
        val q = queue(engine)
        q.speak("Nada")
        assertTrue(engine.spoken.isEmpty())
        assertFalse(q.speaking.value)
    }

    @Test
    fun usesTheConfiguredVoice() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        val spec = VoiceSpec(rate = 0.9f, pitch = 1.1f)
        q.setVoice(spec)
        q.speak("Olá")
        assertEquals(listOf(spec), engine.voices)
    }

    @Test
    fun textWithNothingToReadIsIgnored() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("  **  😀  ")
        assertTrue(engine.spoken.isEmpty())
    }

    @Test
    fun cleansMarkersMarkdownAndEmojis() {
        assertEquals("Controle o centro do tabuleiro.", cleanForSpeech("Controle o [[centro]] do tabuleiro."))
        assertEquals("Isso é uma garfada.", cleanForSpeech("Isso é uma [[garfada|ataque duplo]]."))
        assertEquals("Muito bem, ótimo lance!", cleanForSpeech("**Muito bem**, _ótimo_ lance! 😀👏"))
        assertEquals("Atenção à promoção", cleanForSpeech("Atenção ⚠️ à promoção"))
        assertEquals("Não é xeque-mate, é afogamento.", cleanForSpeech("Não é xeque-mate,\n é   afogamento."))
    }
}
