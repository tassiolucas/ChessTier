package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

private class RecordingSpeech : SpeechEngine {
    val spoken = mutableListOf<String>()
    override val available = true
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        spoken += text
        onDone()
    }
    override fun stop() {}
}

/** #265: the opening greeting stays in the coach bubble but never goes to the TTS. */
class GreetingNotSpokenTest {
    @Test
    fun firstOpenShowsGreetingButDoesNotSpeakIt() = runTest {
        val engine = RecordingSpeech()
        val queue = SpeechQueue(engine, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        val progress = app.chesstier.data.InMemoryProgressRepository().also { it.markIntroVideoSeen("sarah") } // AC-VOZ-16: já apresentada nas Lições
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), speech = queue, progress = progress)
        facade.initialize()
        assertTrue(facade.coachFeed.value.any { "Prazer em te conhecer" in it }, "greeting still in the bubble")
        assertTrue(engine.spoken.none { "Prazer em te conhecer" in it }, "spoken: ${engine.spoken}")
    }
}
