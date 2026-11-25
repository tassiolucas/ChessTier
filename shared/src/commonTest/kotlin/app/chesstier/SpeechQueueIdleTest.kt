package app.chesstier

import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** #625: a fala do início do jogo espera a abertura da lição acabar (fila), não a corta nem troca o balão por cima. */
@OptIn(ExperimentalCoroutinesApi::class)
class SpeechQueueIdleTest {
    private class Manual : SpeechEngine {
        override val available = true
        val spoken = mutableListOf<String>()
        var finish: () -> Unit = {}
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text; finish = onDone }
        override fun stop() {}
    }

    @Test
    fun awaitIdleWaitsForTheSpeechInProgressAndTheOnesQueuedBehindIt() = runTest {
        val engine = Manual()
        val queue = SpeechQueue(engine, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        queue.speak("Nesta partida você pensa no valor das peças.")
        val idle = async(UnconfinedTestDispatcher(testScheduler)) { queue.awaitIdle() }
        assertFalse(idle.isCompleted, "returned while the opening was still playing")
        engine.finish()
        assertTrue(idle.isCompleted)
        assertEquals(1, engine.spoken.size)
    }

    @Test
    fun awaitIdleReturnsAtOnceWhenNothingIsPlaying() = runTest {
        val queue = SpeechQueue(Manual(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        queue.awaitIdle()
    }
}
