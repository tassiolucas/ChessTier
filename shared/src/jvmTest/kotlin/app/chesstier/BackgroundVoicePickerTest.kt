package app.chesstier

import app.chesstier.speech.BackgroundVoicePicker
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * #607: `TextToSpeech.getVoices()` (binder síncrono) rodava na Main dentro de `AndroidSpeechEngine.onInit`: ANR na abertura a frio.
 * A escolha da voz agora passa pelo [BackgroundVoicePicker]; a "Main" aqui é a thread que chama `start()`.
 */
class BackgroundVoicePickerTest {
    private val loadThread = AtomicReference<String>()
    private val picked = AtomicReference<String?>("unset")
    private val done = CountDownLatch(1)

    private fun runOnFakeMain(load: () -> String?): String {
        val caller = AtomicReference<String>()
        val main = Thread({
            caller.set(Thread.currentThread().name)
            BackgroundVoicePicker(
                load = { loadThread.set(Thread.currentThread().name); load() },
                onPicked = { picked.set(it); done.countDown() },
            ).start()
        }, "fake-main")
        main.start(); main.join()
        assertTrue(done.await(5, TimeUnit.SECONDS), "a voz nunca foi entregue")
        return caller.get()
    }

    @Test fun getVoicesNeverRunsOnTheCallingThread() {
        val caller = runOnFakeMain { "pt-BR-voz" }
        assertEquals("fake-main", caller)
        assertTrue(loadThread.get() != "fake-main", "getVoices rodou na Main (${loadThread.get()})")
    }

    @Test fun deliversThePickedVoice() {
        runOnFakeMain { "pt-BR-voz" }
        assertEquals("pt-BR-voz", picked.get())
    }

    @Test fun aFailingLookupKeepsTheDefaultVoice() {
        runOnFakeMain { error("binder morreu") }
        assertNull(picked.get())
    }
}
