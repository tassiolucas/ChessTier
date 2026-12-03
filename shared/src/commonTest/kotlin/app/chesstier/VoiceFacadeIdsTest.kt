package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.coach.writer.OpeningIdeaWriter
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

private const val PULO = "859d8bb3fdac2f077bb4200a0ecb3eccd4261473658fbf09a0b357dc7e106c01"
private const val GARFO = "4aa7ae550a911a655d621e404c8b4788ae9e99e25fcd09b00a31b1afddd79f17"

/** Entradas do manifest real da Sarah (ids, hashes e tamanhos como publicados), o suficiente para o garfo. */
private const val MANIFEST = """{"schema":1,"coachId":"sarah","voiceVersion":1,"generatedAt":"2026-11-24T02:44:47Z","lines":{
"$GARFO":{"id":"TATICA.garfo.1","text":"Isso é um garfo: uma peça só ataca duas. Eu salvo uma e você leva a outra.","pack":"base","tag":"excited","durationMs":5736,"bytes":10},
"$PULO":{"id":"BORDAO.acerto.2","text":"Pulo certeiro.","pack":"base","tag":"playful","durationMs":1584,"bytes":10}}}"""

private const val CATALOG = """{"coach":"sarah","frases":{},"eventos":[
 {"id":"TATICA.garfo.1","texto":"Isso é um [[garfo]]: uma peça só ataca duas. Eu salvo uma e você leva a outra."}],"bordoes":[{"id":"BORDAO.acerto.2","texto":"Pulo certeiro."}]}"""

/** Integração #640: CatalogWriter → TrainingFacade → SpeechQueue → PackSpeechEngine → VoicePackRepository com o manifest da Sarah. */
class VoiceFacadeIdsTest {
    private class Net : VoicePackSource {
        override suspend fun fetchText(url: String): String? = if (url.endsWith("manifest.json")) MANIFEST else null
        override suspend fun fetchBytes(url: String): ByteArray? = if (url.endsWith(".mp3")) ByteArray(10) { 1 } else null
    }

    private class Disk : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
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

    private fun forkPraise(ply: Int) = UtteranceSpec(
        Intent.PRAISE,
        MoveInsight(
            ply = ply, mover = Side.WHITE, isPlayer = true, piece = PieceType.KNIGHT, from = "g5", to = "f7", san = "Nf7",
            quality = MoveQuality.GOOD, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.MIDDLEGAME,
        ),
        ConceptHit(Concept.FORK, squares = listOf("e5"), pieces = listOf(PieceType.KNIGHT)),
        event = CommentaryEvent.T1,
    )

    @Test
    fun aCatalogLineSpokenByTheFacadeReachesThePackByIdAndLogsPlay() = runBlocking {
        val logs = mutableListOf<String>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, ttsFreeCoaches = setOf("sarah")), Net(), Disk(), scope)
        val engine = PackSpeechEngine(NoTts, repo, Player(), scope) { logs += it }
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(app.chesstier.data.PlayerProfile().copy(coachId = "sarah"))
        // Como o app monta (DefaultCoachWriter): o redator do catálogo embrulhado no das ideias de abertura.
        val writer = OpeningIdeaWriter(BankLoadingWriter(Random(1), loadBank = { null }, loadCatalog = { EventCatalog.parse(CATALOG) })) { null }
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = progress,
            writer = writer, speech = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined)), voicePack = repo,
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        facade.initialize()
        repo.prepare("sarah")
        // Bordão (1 em 3) + frase: o texto inteiro não está no manifest, só os ids dos dois.
        for (ply in 3..40 step 2) facade.speak(forkPraise(ply))
        withContext(Dispatchers.Default) { delay(300) }
        assertTrue(logs.any { it.startsWith("play BORDAO.acerto.2") }, "nenhum bordão tocou: $logs")
        assertTrue(logs.none { it.startsWith("miss") }, "logs=$logs")
    }
}
