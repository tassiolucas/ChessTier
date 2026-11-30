package app.chesstier

import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-VOZ-03 (#650/#768): a fala da Sarah numa lição com outro coach escolhido depende de o manifest dela ficar no repositório.
 * `select("phael")` carrega o manifest do phael (inválido para ele → removido) e o da Sarah ao mesmo tempo; se a gravação do mapa de
 * manifests não é atômica, a remoção do phael sobrescreve o manifest que a Sarah acabou de gravar e as falas dela viram `miss`.
 * Sem sleep: as duas cargas se encontram numa trava (CountDownLatch) e saem juntas, e o teste espera as corrotinas acabarem (join).
 */
class VoicePackManifestRaceTest {
    private val manifest = this::class.java.getResource("/fixtures/sarah-manifest-1.json")!!.readText()

    /** As duas cargas de manifest (phael e Sarah) só voltam depois que ambas chegaram: o fim delas é simultâneo. */
    private inner class MeetingNet : VoicePackSource {
        private val both = CountDownLatch(2)
        override suspend fun fetchText(url: String): String? {
            both.countDown()
            both.await(CEILING_S, TimeUnit.SECONDS) // teto só para o teste falhar em vez de travar
            return if (url.endsWith("manifest.json")) manifest else null
        }
        override suspend fun fetchBytes(url: String): ByteArray? = null
    }

    private class Disk : VoicePackStore {
        private val files = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (files.containsKey(name)) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    @Test fun choosingAnotherCoachNeverLosesSarahsManifestWhenBothLoadsFinishTogether() {
        val lost = mutableListOf<Int>()
        repeat(ROUNDS) { round ->
            val job = Job()
            val scope = CoroutineScope(Dispatchers.Default + job)
            val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, ttsFreeCoaches = setOf("sarah")), MeetingNet(), Disk(), scope)
            repo.select("phael")
            runBlocking { job.children.toList().joinAll() }
            if (!repo.hasPackFor("sarah")) lost += round
            job.cancel()
        }
        assertEquals(emptyList<Int>(), lost, "rodadas em que o manifest da Sarah foi sobrescrito pela carga do phael")
    }

    private companion object {
        const val ROUNDS = 300
        const val CEILING_S = 10L
    }
}
