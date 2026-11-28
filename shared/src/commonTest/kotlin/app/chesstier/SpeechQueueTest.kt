package app.chesstier

import app.chesstier.speech.SpeechEngine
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
    fun aNewSpeechCutsTheCurrentOneAtOnce() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Comentário de rotina")
        q.speak("Cuidado, você perdeu a dama!")
        assertEquals(listOf("Comentário de rotina", "Cuidado, você perdeu a dama!"), engine.spoken)
        assertEquals(1, engine.stops, "the old audio is stopped before the new one starts")
        assertTrue(q.speaking.value)
        engine.finish()
        assertFalse(q.speaking.value)
    }

    @Test
    fun nothingWaitsBehindTheCurrentSpeech() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Primeira")
        q.speak("Segunda")
        q.speak("Terceira")
        assertEquals(listOf("Primeira", "Segunda", "Terceira"), engine.spoken)
        engine.finish() // the end of the last one
        assertEquals(3, engine.spoken.size, "no old speech plays after the balloon changed")
        assertFalse(q.speaking.value)
    }

    @Test
    fun mutedDoesNotSpeakAndSilencesCurrent() = runTest(UnconfinedTestDispatcher()) {
        val engine = FakeEngine()
        val q = queue(engine)
        q.speak("Falando")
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
