package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.SARAH_VOICE_VERSION
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-03 (#650), regressão da fila de voz: com o manifest real da Sarah (fixture), cada fala de Primeiros passos, da lição 1 e da
 * revisão, falada como a tela fala (`speakLesson` só com o texto, sem ids), toca o clipe do catálogo (`play <id>`), nunca `miss`.
 */
class LessonVoiceRealManifestTest {
    private val manifest = this::class.java.getResource("/fixtures/sarah-manifest-2.json")!!.readText()
    private val catalogFile = File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json")

    private inner class Net(val latency: Long = 0) : VoicePackSource {
        override suspend fun fetchText(url: String): String? = delayed().let { null } ?: if (url.endsWith("manifest.json")) manifest else null
        // O MP3 vem com o tamanho que o manifest declara (senão o repositório o descarta).
        private val sizes = Json.parseToJsonElement(manifest).jsonObject.getValue("lines").jsonObject
            .mapValues { it.value.jsonObject["bytes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 10 }
        private suspend fun delayed() { if (latency > 0) delay(latency) }
        override suspend fun fetchBytes(url: String): ByteArray? = when {
            url.endsWith(".mp3") -> ByteArray(sizes[url.substringAfterLast('/').removeSuffix(".mp3")] ?: 10) { 1 }
            url.endsWith(".json") -> ByteArray(10) { 1 }
            else -> null
        }
    }

    private class Disk : VoicePackStore {
        val files: MutableMap<String, ByteArray> = java.util.concurrent.ConcurrentHashMap()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Player : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) = onFinished(true)
        override fun stop() {}
    }

    private object NoTts : SpeechEngine {
        override val available = false
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private fun catalog(): Map<String, String> =
        (Json.parseToJsonElement(catalogFile.readText()).jsonObject.let { root ->
            listOf("eventos", "bordoes", "licoes", "falas").flatMap { (root[it] as? JsonArray).orEmpty() }
        }).associate { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    /** Log do motor com espera por evento: acorda quando a linha chega, em vez de dormir um tempo fixo e torcer. */
    private class PlayLog {
        private val lock = Object()
        private val lines = mutableListOf<String>()
        fun add(line: String) = synchronized(lock) { lines += line; lock.notifyAll() }
        fun size() = synchronized(lock) { lines.size }
        fun since(from: Int) = synchronized(lock) { lines.drop(from) }
        /** Volta assim que há um `play <id>` depois de [from]; o [limitMs] é só o teto para o teste falhar em vez de travar. */
        fun awaitPlay(id: String, from: Int, limitMs: Long): Boolean = synchronized(lock) {
            val end = System.nanoTime() + limitMs * 1_000_000
            while (lines.drop(from).none { it.startsWith("play $id") }) {
                val left = (end - System.nanoTime()) / 1_000_000
                if (left <= 0) return@synchronized false
                lock.wait(left)
            }
            true
        }
    }

    private fun speakAll(prefix: String, ids: List<String>, coach: String = "sarah", prepared: Boolean = true, slowNet: Boolean = false) = runBlocking {
        val logs = PlayLog()
        val scope = CoroutineScope(if (slowNet) Dispatchers.Default else Dispatchers.Unconfined)
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", SARAH_VOICE_VERSION, packCoaches = setOf("sarah")), Net(if (slowNet) 200 else 0), Disk(), scope)
        val engine = PackSpeechEngine(repo, Player(), scope) { logs.add(it) }
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(app.chesstier.data.PlayerProfile().copy(coachId = coach))
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = progress,
            speech = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined)), voicePack = repo,
        )
        facade.initialize()
        if (prepared) repo.prepare("sarah")
        val lines = catalog()
        val missing = ids.filter { it !in lines }
        assertTrue(missing.isEmpty(), "$prefix: ids fora do catálogo $missing")
        val failed = mutableListOf<String>()
        for (id in ids) {
            val before = logs.size()
            facade.speakLesson(lines.getValue(id))
            if (!withContext(Dispatchers.Default) { logs.awaitPlay(id, before, WAIT_LIMIT_MS) }) failed += "$id -> ${logs.since(before)}"
        }
        assertEquals(emptyList<String>(), failed, "$prefix: falas sem play com id")
    }

    private companion object { const val WAIT_LIMIT_MS = 20_000L }

    /** Clipes que seguem no pacote publicado mas saíram do catálogo (o áudio diz algo que não vale mais). */
    private val retiredIds = setOf(
        "REV.cena.custou.1", // #737: dizia "seta verde"; a seta tem cor única
        "PASSOS.intro.1", // AC-TUT-12: dizia "Oi, eu sou a Sarah!"; a abertura do tutorial não se apresenta de novo (fala nova PASSOS.intro_zero.1, a gravar)
    )

    private fun idsOf(prefix: String): List<String> =
        Json.parseToJsonElement(manifest).jsonObject.getValue("lines").jsonObject.values
            .map { it.jsonObject.getValue("id").jsonPrimitive.content }.filter { it.startsWith(prefix) && it !in retiredIds }.sorted()

    @Test fun firstStepsLinesPlayWithTheirIds() = speakAll("PASSOS", idsOf("PASSOS."))

    @Test fun lessonOneLinesPlayWithTheirIds() = speakAll("LICAO", idsOf("LICAO.l01_").ifEmpty { idsOf("LICAO.geral_") })

    @Test fun reviewLinesPlayWithTheirIds() = speakAll("REV", idsOf("REV."))

    /** Coach escolhido que não é a Sarah, sem TTS no aparelho e o pacote dela ainda carregando (primeira abertura): a lição toca. */
    @Test fun lessonLinesPlayWhenTheChosenCoachIsNotSarahAndThePackIsStillLoading() =
        speakAll("PASSOS", idsOf("PASSOS.").take(12), coach = "raffi", prepared = false, slowNet = true)

    /**
     * AC-VOZ-19 (#949): "essa primeira fala está muda, sem áudio". A abertura de Primeiros passos ("Aqui eu te ensino xadrez do zero…"),
     * falada como a tela fala (só o texto de `fs_intro_zero_text`), toca o clipe `PASSOS.intro_zero.1` do pacote real (sarah/2): `play <id>`, nunca `miss`.
     * Vermelho enquanto o MP3 não estiver publicado e o manifest da fixture não o tiver; `idsOf("PASSOS.")` sozinho não pegaria (só enxerga ids que já estão no manifest).
     */
    @Test fun `AC-VOZ-19 a abertura de Primeiros passos toca o clipe PASSOS_intro_zero_1`() {
        val id = "PASSOS.intro_zero.1"
        assertTrue(id in idsOf("PASSOS."), "$id sem clipe no manifest sarah/2 da fixture: gere e publique o MP3 (docs/voz/lote6-pendentes.md) e atualize sarah-manifest-2.json")
        speakAll("PASSOS", listOf(id))
    }

    @Test fun theNewSubjectLineOfTheMatchPlays() = speakAll("MEMORIA", listOf("MEMORIA.novo.1"))

    /** O "Assunto novo…" é sob demanda, mas MEMORIA é abertura (#663): o prefetch já o deixa em disco, e o aquecimento da partida o mantém. */
    @Test fun warmUpPutsTheNewSubjectLineOnDisk() = runBlocking {
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", SARAH_VOICE_VERSION, packCoaches = setOf("sarah")), Net(), Disk(), CoroutineScope(Dispatchers.Default))
        repo.prepare("sarah")
        val text = app.chesstier.speech.cleanForSpeech(catalog().getValue("MEMORIA.novo.1"))
        assertEquals(app.chesstier.speech.AudioState.READY, repo.audioState(emptyList(), text, "sarah"))
        repo.warmUp("sarah")
        withContext(Dispatchers.Default) { delay(500) }
        assertEquals(app.chesstier.speech.AudioState.READY, repo.audioState(emptyList(), text, "sarah"))
    }
}
