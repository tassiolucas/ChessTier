package app.chesstier

import app.chesstier.speech.ForegroundSync
import app.chesstier.speech.ProcessForeground
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.BeforeTest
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

    private var process = ProcessForeground() // Activities do mesmo processo compartilham o estado

    @BeforeTest fun newProcess() { process = ProcessForeground() }

    private fun queue(engine: Engine) = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined))

    @Test fun recreatedActivityStartedBeforeFacadeIsPublishedSpeaksWithEngine() {
        val engine = Engine()
        val q = queue(engine) // o facade (e a fila) sobrevive à Activity
        val old = ForegroundSync(process)
        old.attach(q::setForeground)
        old.onStart()
        old.onStop() // recriação: a velha para -> segundo plano

        val fresh = ForegroundSync(process)
        fresh.onStart() // facade ainda nulo na Activity nova
        fresh.attach(q::setForeground) // facade publicado
        q.speak("Lance desfeito.", owner = "sarah")

        assertEquals(listOf("Lance desfeito."), engine.spoken, "primeiro plano: fala pelo motor, não só texto")
    }

    @Test fun reallyInBackgroundStillSilent() {
        val engine = Engine()
        val q = queue(engine)
        val sync = ForegroundSync(process)
        sync.attach(q::setForeground)
        sync.onStart(); sync.onStop()
        q.speak("Oi.", owner = "sarah")
        assertEquals(emptyList(), engine.spoken)
    }

    @Test fun startAfterAttachGoesForeground() {
        val engine = Engine()
        val q = queue(engine)
        val sync = ForegroundSync(process)
        sync.attach(q::setForeground)
        sync.onStart()
        q.speak("Oi.", owner = "sarah")
        assertEquals(listOf("Oi."), engine.spoken)
    }

    // AC-VOZ-12 / #728 (QA do #1005): `am start -d chesstier-debug://...` sem force-stop cria OUTRA MainActivity (standard) no mesmo
    // processo. A ordem real é: nova.onStart, (facade já pronto) nova.attach, e só então antiga.onStop. O estado é do PROCESSO.
    @Test fun secondActivityStartedThenOldStopsKeepsProcessForeground() {
        val engine = Engine()
        val q = queue(engine)
        val old = ForegroundSync(process)
        old.onStart(); old.attach(q::setForeground)

        val fresh = ForegroundSync(process)
        fresh.onStart(); fresh.attach(q::setForeground)
        old.onStop() // a antiga para DEPOIS de a nova estar na frente
        q.speak("Lance desfeito.", owner = "sarah")

        assertEquals(listOf("Lance desfeito."), engine.spoken, "a nova activity está iniciada: processo em primeiro plano")
    }

    @Test fun lateAttachOfOldActivityDoesNotOverwriteForeground() {
        val engine = Engine()
        val q = queue(engine)
        val old = ForegroundSync(process)
        old.onStart() // facade ainda nulo
        val fresh = ForegroundSync(process)
        fresh.onStart()
        old.onStop() // facade ainda nulo
        fresh.attach(q::setForeground) // a nova publica primeiro: primeiro plano
        old.attach(q::setForeground) // attach TARDIO da antiga (já parada) termina depois do AppStartup da nova
        q.speak("Lance desfeito.", owner = "sarah")

        assertEquals(listOf("Lance desfeito."), engine.spoken, "attach tardio da antiga usa o estado do processo")
    }

    @Test fun homeWithTwoActivitiesStillCutsSpeech() {
        val engine = Engine()
        val q = queue(engine)
        val old = ForegroundSync(process)
        old.onStart(); old.attach(q::setForeground)
        val fresh = ForegroundSync(process)
        fresh.onStart(); fresh.attach(q::setForeground)
        old.onStop()
        fresh.onStop() // HOME: nenhuma activity iniciada
        q.speak("Oi.", owner = "sarah")
        assertEquals(emptyList(), engine.spoken, "HOME corta a fala")
    }

    // AC-VOZ-12: rotação/font_scale não corta a fala em curso (o onStop da velha vem com isChangingConfigurations=true).
    @Test fun recreationDoesNotCutSpeechButHomeDoes() {
        val engine = Engine()
        val q = queue(engine)
        val old = ForegroundSync(process)
        old.onStart(); old.attach(q::setForeground)
        old.onStop(changingConfigurations = true)
        q.speak("Durante a rotação.", owner = "sarah")
        assertEquals(listOf("Durante a rotação."), engine.spoken, "recriação: segue em primeiro plano")

        val fresh = ForegroundSync(process)
        fresh.onStart()
        fresh.onStop() // HOME
        q.speak("Oi.", owner = "sarah")
        assertEquals(listOf("Durante a rotação."), engine.spoken, "HOME corta")
    }
}
