package app.chesstier

import app.chesstier.journey.Roster
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-17 (#889): nenhum tutor (a Sarah e os andares 2 a 12) chama o TTS do aparelho. Só toca o clipe do pacote (ElevenLabs/R2);
 * fala sem clipe aparece só em texto, sem som, em qualquer caminho (sem pacote, sem clipe, sem rede, player que falha, "opinião").
 */
class NoTtsForAnyTutorTest {
    private val PULO = "859d8bb3fdac2f077bb4200a0ecb3eccd4261473658fbf09a0b357dc7e106c01"
    private val manifest = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{
"$PULO":{"id":"BORDAO.acerto.2","text":"Pulo certeiro.","pack":"base","durationMs":1584,"bytes":10}}}"""

    private inner class Net(val online: Boolean) : VoicePackSource {
        override suspend fun fetchText(url: String): String? = if (online && url.endsWith("/sarah/1/manifest.json")) manifest else null
        override suspend fun fetchBytes(url: String): ByteArray? = if (online && url.endsWith(".mp3")) ByteArray(10) { 1 } else null
    }

    private class Disk : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Player(val works: Boolean) : AudioPlayer {
        var played = 0
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) { played++; onFinished(works) }
        override fun stop() {}
    }

    private fun everyTutor() = Roster.all.map { it.id }.also { assertEquals(12, it.size, "Sarah e os andares 2 a 12") }

    @Test
    fun acVoz17_noTutorSpeaksThroughTtsInAnyPath() {
        for (online in listOf(true, false)) for (playerWorks in listOf(true, false)) for (owner in everyTutor()) {
            val logs = mutableListOf<String>()
            val player = Player(playerWorks)
            val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, packCoaches = setOf("sarah")), Net(online), Disk(), CoroutineScope(Dispatchers.Unconfined))
            runBlocking { repo.prepare("sarah") }
            val engine = PackSpeechEngine(repo, player, null) { logs += it }
            var done = 0
            engine.speak("Fala sem clipe.", VoiceSpec(), emptyList(), owner) { done++ }
            engine.speak("Pulo certeiro.", VoiceSpec(), listOf("BORDAO.acerto.2"), owner) { done++ }
            val where = "owner=$owner online=$online player=$playerWorks"
            assertTrue(logs.none { "motor=tts" in it }, "log com motor=tts ($where): $logs")
            assertEquals(2, done, "toda fala termina, com ou sem som ($where)")
            // Sem clipe nunca toca nada: o único som possível é o clipe "Pulo certeiro." da Sarah.
            assertTrue(player.played <= 1, "tocou mais que o clipe do pacote ($where): ${player.played}")
            if (owner != "sarah") assertEquals(0, player.played, "só a Sarah tem clipe no pacote ($where)")
            assertTrue(logs.any { "owner=$owner" in it && "motor=texto" in it }, "a fala sem clipe tem de ficar só em texto ($where): $logs")
        }
    }

    /** Sem caminho de TTS no app: nenhuma classe de motor de fala além do pacote e do mudo, e nenhuma API de TTS da plataforma. */
    @Test
    fun acVoz17_theAppHasNoTtsCodeAtAll() {
        val roots = listOf("src", "../composeApp/src").map { File(it) }.filter { it.exists() }
        val main = roots.flatMap { it.walkTopDown().filter { f -> f.isFile && f.extension == "kt" && "/build/" !in f.path && !f.path.contains("Test/") } }
        assertTrue(main.size > 100, "não achou as fontes (${main.size}); o teste roda em shared/")
        val api = Regex("""android\.speech\.tts|TextToSpeech|AVSpeechSynthesizer|AVSpeechUtterance|AVSpeechSynthesisVoice""")
        val offenders = main.filter { api.containsMatchIn(it.readText()) }.map { it.path }
        assertEquals(emptyList(), offenders, "API de TTS da plataforma no app")
        val implementors = main.filter { Regex(""":\s*SpeechEngine\s*\{""").containsMatchIn(it.readText()) }.map { it.name }.sorted()
        assertEquals(listOf("PackSpeechEngine.kt", "SpeechEngine.kt"), implementors, "só o motor de pacote e o mudo (NoopSpeechEngine) implementam SpeechEngine")
    }
}
