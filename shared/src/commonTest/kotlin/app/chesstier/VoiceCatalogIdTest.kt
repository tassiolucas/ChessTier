package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.CatalogWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.cleanForSpeech
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val GARFO = "4aa7ae550a911a655d621e404c8b4788ae9e99e25fcd09b00a31b1afddd79f17"
private const val PULO = "859d8bb3fdac2f077bb4200a0ecb3eccd4261473658fbf09a0b357dc7e106c01"
private const val MATE = "7874872dfdb4783b73aaa713ac7fce0c226a1add6e62f0b0774dfa7bdb545144"

/** Três entradas do manifest real da Sarah (https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev/sarah/1/manifest.json): ids, textos, hashes, durações e tamanhos como publicados. */
private const val REAL_MANIFEST = """{"schema":1,"coachId":"sarah","voiceVersion":1,"generatedAt":"2026-11-24T02:44:47Z","lines":{
"$MATE":{"id":"ALERTA.mate1.1","text":"Cuidado: eu tenho xeque-mate no próximo lance se você deixar. Defenda o rei agora.","pack":"base","tag":"concerned","durationMs":5736,"bytes":69164,"alignment":"$MATE.json"},
"$GARFO":{"id":"TATICA.garfo.1","text":"Isso é um garfo: uma peça só ataca duas. Eu salvo uma e você leva a outra.","pack":"base","tag":"excited","durationMs":5736,"bytes":69164,"alignment":"$GARFO.json"},
"$PULO":{"id":"BORDAO.acerto.2","text":"Pulo certeiro.","pack":"base","tag":"playful","durationMs":1584,"bytes":19340,"alignment":"$PULO.json"}}}"""

private val SIZES = mapOf(MATE to 69164, GARFO to 69164, PULO to 19340)

/** O catálogo do app, com o texto do garfo um pouco diferente do que foi gravado (o "a outra" virou "outra"). */
private const val DRIFTED_CATALOG = """{"coach":"sarah","frases":{},"eventos":[
 {"id":"TATICA.garfo.1","texto":"Isso é um [[garfo]]: uma peça só ataca duas. Eu salvo uma e você leva outra."},
 {"id":"ALERTA.mate1.1","texto":"Cuidado: eu tenho xeque-mate no próximo lance se você deixar. Defenda o rei agora."}],
 "bordoes":[{"id":"BORDAO.acerto.2","texto":"Pulo certeiro."}]}"""

private class RealNet : VoicePackSource {
    override suspend fun fetchText(url: String): String? = if (url.endsWith("manifest.json")) REAL_MANIFEST else null
    override suspend fun fetchBytes(url: String): ByteArray? {
        val file = url.substringAfterLast('/')
        val hash = file.substringBefore('.')
        val size = SIZES[hash] ?: return null
        return if (file.endsWith(".mp3")) ByteArray(size) { 1 } else {
            """{"words":[{"w":"um","start":0.1,"end":0.3},{"w":"dois","start":0.5,"end":0.9}]}""".encodeToByteArray()
        }
    }
}

private class RealDisk : VoicePackStore {
    val files = mutableMapOf<String, ByteArray>()
    override fun read(name: String) = files[name]
    override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
    override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
    override fun delete(name: String) {
        files.remove(name)
    }
}

private class Recorder : AudioPlayer {
    val played = mutableListOf<AudioRef>()
    private var finish: ((Boolean) -> Unit)? = null
    override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
        played += ref
        finish = onFinished
    }
    override fun stop() {
        finish = null
    }
    fun end() = finish?.invoke(true)
}

private class Platform : SpeechEngine {
    val spoken = mutableListOf<String>()
    override val available = true
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        spoken += text
        onDone()
    }
    override fun stop() {}
}

private val sarah = CoachPersona("sarah", "Sarah", feminine = true, voice = CoachVoice())

private fun forkPraise() = UtteranceSpec(
    Intent.PRAISE,
    MoveInsight(
        ply = 3, mover = Side.WHITE, isPlayer = true, piece = PieceType.KNIGHT, from = "g5", to = "f7", san = "Nf7",
        quality = MoveQuality.GOOD, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.MIDDLEGAME,
    ),
    ConceptHit(Concept.FORK, squares = listOf("e5"), pieces = listOf(PieceType.KNIGHT)),
    event = CommentaryEvent.T1,
)

class VoiceCatalogIdTest {
    private val scope = TestScope(UnconfinedTestDispatcher())
    private val disk = RealDisk()
    private val repo = VoicePackRepository(VoicePackConfig(baseUrl = "https://x/sarah", ttsFreeCoaches = setOf("sarah")), RealNet(), disk, scope)
    private val logs = mutableListOf<String>()

    /** As linhas `play`/`miss`; a linha `fala …` (uma por fala, #665) tem os testes dela abaixo. */
    private val playLogs get() = logs.filterNot { it.startsWith("fala ") }
    private val player = Recorder()
    private val platform = Platform()
    private val engine = PackSpeechEngine(platform, repo, player, scope) { logs += it }

    /** Uma fala do CatalogWriter com bordão (1 em 1) e frase, como o app a monta. */
    private suspend fun sarahLine() = assertNotNull(
        CatalogWriter(EventCatalog.parse(DRIFTED_CATALOG), Random(1), flourishOneIn = 1)
            .writeLine(forkPraise(), WriterContext("Tássio", sarah)),
    )

    @Test fun aCatalogWriterLineResolvesTheRealManifestMp3sByIdEvenWhenTheTextDrifted() = runTest {
        repo.select("sarah"); repo.prepare("sarah")
        val line = sarahLine()
        assertEquals(listOf("BORDAO.acerto.2", "TATICA.garfo.1"), line.ids)
        val spoken = cleanForSpeech(line.text)
        assertNull(repo.lookup(spoken), "o texto mudou: o hash do texto não acha mais o MP3")
        val clips = assertNotNull(repo.lookupClips(line.ids, spoken))
        assertEquals(listOf(PULO, GARFO), clips.map { it.hash })
        assertEquals(listOf("/cache/sarah/1/$PULO.mp3", "/cache/sarah/1/$GARFO.mp3"), clips.map { it.audio.path })
    }

    @Test fun theEnginePlaysBothClipsInOrderAndLogsPlayIdHash() = runTest {
        repo.select("sarah"); repo.prepare("sarah")
        val line = sarahLine()
        var done = false
        var cue: SpeechCue? = null
        engine.setCueListener { cue = it }
        engine.speak(cleanForSpeech(line.text), VoiceSpec(), line.ids) { done = true }
        assertEquals(listOf("play BORDAO.acerto.2 ${PULO.take(8)}"), playLogs)
        assertNotNull(cue, "o balão acompanha a fala inteira")
        assertEquals(4, cue!!.alignment!!.words.size)
        assertEquals(1584 + 500, cue!!.alignment!!.words[3].startMs, "a frase começa depois do bordão")
        player.end()
        assertEquals(listOf("play BORDAO.acerto.2 ${PULO.take(8)}", "play TATICA.garfo.1 ${GARFO.take(8)}"), playLogs)
        assertEquals(2, player.played.size)
        player.end()
        assertTrue(done)
        assertNull(cue)
        assertTrue(platform.spoken.isEmpty(), "a Sarah nunca usa o TTS")
    }

    @Test fun aLineWithoutAudioLogsMissAndStaysTextOnly() = runTest {
        repo.select("sarah"); repo.prepare("sarah")
        var done = false
        engine.speak("Essa fala não está no pacote e é bem comprida, passa de quarenta letras.", VoiceSpec(), listOf("NAO.existe.9")) { done = true }
        assertEquals(listOf("miss Essa fala não está no pacote e é bem com"), playLogs)
        assertTrue(logs.any { it.startsWith("fala ") && "ids=NAO.existe.9" in it && "motor=text" in it && "hasPack=true" in it }, "a fala sem clipe não deixou a linha de diagnóstico: $logs")
        assertTrue(done)
        assertTrue(player.played.isEmpty())
        assertTrue(platform.spoken.isEmpty())
    }

    @Test fun textLookupStillWorksWithoutIds() = runTest {
        repo.select("sarah"); repo.prepare("sarah")
        assertNotNull(repo.lookup("Pulo certeiro."))
        engine.speak("Pulo certeiro.", VoiceSpec()) {}
        assertEquals(listOf("play BORDAO.acerto.2 ${PULO.take(8)}"), playLogs)
    }
}
