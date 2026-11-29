package app.chesstier

import app.chesstier.speech.ForegroundSync
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-VOZ-12 / #728: com o app em primeiro plano a fala usa o motor (pack/tts), inclusive depois de recriar a Activity
 * (font_scale): o `onStop` da velha marca segundo plano e o `onStart` da nova chega com o facade ainda nulo.
 */
class ForegroundSyncTest {
    private class Engine : SpeechEngine {
        override val available = true
        val spoken = mutableListOf<String>()
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text }
        override fun stop() {}
    }

    private fun queue(engine: Engine) = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined))

    @Test fun recreatedActivityStartedBeforeFacadeIsPublishedSpeaksWithEngine() {
        val engine = Engine()
        val q = queue(engine) // o facade (e a fila) sobrevive à Activity
        val old = ForegroundSync()
        old.attach(q::setForeground)
        old.onStart()
        old.onStop() // recriação: a velha para -> segundo plano

        val fresh = ForegroundSync()
        fresh.onStart() // facade ainda nulo na Activity nova
        fresh.attach(q::setForeground) // facade publicado
        q.speak("Lance desfeito.", owner = "sarah")

        assertEquals(listOf("Lance desfeito."), engine.spoken, "primeiro plano: fala pelo motor, não só texto")
    }

    @Test fun reallyInBackgroundStillSilent() {
        val engine = Engine()
        val q = queue(engine)
        val sync = ForegroundSync()
        sync.attach(q::setForeground)
        sync.onStart(); sync.onStop()
        q.speak("Oi.", owner = "sarah")
        assertEquals(emptyList(), engine.spoken)
    }

    @Test fun startAfterAttachGoesForeground() {
        val engine = Engine()
        val q = queue(engine)
        val sync = ForegroundSync()
        sync.attach(q::setForeground)
        sync.onStart()
        q.speak("Oi.", owner = "sarah")
        assertEquals(listOf("Oi."), engine.spoken)
    }
}
