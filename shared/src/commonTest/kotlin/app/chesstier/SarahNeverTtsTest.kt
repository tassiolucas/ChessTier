package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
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
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val PULO = "859d8bb3fdac2f077bb4200a0ecb3eccd4261473658fbf09a0b357dc7e106c01"
private const val SARAH_MANIFEST = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{
"$PULO":{"id":"BORDAO.acerto.2","text":"Pulo certeiro.","pack":"base","durationMs":1584,"bytes":10}}}"""

/** #643: a Sarah nunca fala pelo TTS e usa o pacote dela com qualquer coach ativo (aqui, perfil antigo no Phael). */
class SarahNeverTtsTest {
    private class Net : VoicePackSource {
        override suspend fun fetchText(url: String): String? = if (url.endsWith("/sarah/1/manifest.json")) SARAH_MANIFEST else null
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

    private class Tts : SpeechEngine {
        val spoken = mutableListOf<String>()
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text; onDone() }
        override fun stop() {}
    }

    private class Rig(val facade: TrainingFacade, val repo: VoicePackRepository, val tts: Tts, val logs: List<String>)

    private class StubEngine : ChessEngine {
        override suspend fun start(settings: EngineSettings) {}
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame): Move = Move.fromUci("e7e5")!!
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
    }

    /** Redator fixo: devolve sempre a fala que a Sarah tem gravada. */
    private class FixedWriter(val text: String) : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = text
    }

    private suspend fun rig(coach: String, writer: CoachWriter? = null): Rig {
        val logs = mutableListOf<String>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, ttsFreeCoaches = setOf("sarah")), Net(), Disk(), scope)
        val tts = Tts()
        val engine = PackSpeechEngine(tts, repo, Player(), scope) { logs += it }
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(PlayerProfile().copy(coachId = coach))
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = progress,
            speech = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined)), voicePack = repo,
            engine = StubEngine(), writer = writer ?: app.chesstier.coach.director.BasicCoachWriter(),
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        facade.initialize()
        repo.prepare("sarah")
        return Rig(facade, repo, tts, logs)
    }

    private suspend fun settle() = withContext(Dispatchers.Default) { delay(200) }

    @Test
    fun aSarahLessonWithAnOldPhaelProfilePlaysHerMp3NotTheTts() = runBlocking {
        val r = rig("phael")
        r.facade.speakLesson("Pulo certeiro.")
        settle()
        assertTrue(r.logs.any { it.startsWith("play BORDAO.acerto.2") }, "não tocou o MP3 da Sarah: ${r.logs}")
        assertTrue(r.tts.spoken.isEmpty(), "foi para o TTS: ${r.tts.spoken}")
    }

    @Test
    fun aSarahLessonLineWithoutAudioStaysTextOnlyEvenWithPhaelActive() = runBlocking {
        val r = rig("phael")
        r.facade.speakLesson("Essa fala ainda não tem áudio.")
        settle()
        assertTrue(r.tts.spoken.isEmpty(), "foi para o TTS: ${r.tts.spoken}")
        assertTrue(r.logs.any { it.startsWith("miss") }, "sem log de miss: ${r.logs}")
    }

    @Test
    fun phaelOwnLinesWithoutAudioStillUseTheTts() = runBlocking {
        val r = rig("phael")
        r.facade.speak(null) // sem efeito; garante o facade vivo
        val engine = PackSpeechEngine(r.tts, r.repo, Player(), null) {}
        engine.speak("Fala do Phael.", VoiceSpec(), emptyList(), "phael") {}
        assertEquals(listOf("Fala do Phael."), r.tts.spoken)
    }

    @Test
    fun aSarahLineIsNeverTtsWhateverTheActiveCoachIs() = runBlocking {
        val r = rig("lia")
        val engine = PackSpeechEngine(r.tts, r.repo, Player(), null) {}
        engine.speak("Sem áudio.", VoiceSpec(), emptyList(), "sarah") {}
        assertTrue(r.tts.spoken.isEmpty(), "foi para o TTS: ${r.tts.spoken}")
    }

    /** #654: o Jogo livre mostra a Sarah (andar 1) e quem fala é ela, mesmo com o Phael no perfil: pacote dela, nunca o TTS. */
    private fun freePlayIntents() = listOf(
        Intent.PRAISE, Intent.TEACH, Intent.WARN, Intent.EXPLAIN_WHY, Intent.GAME_OVER, Intent.START,
    )

    @Test
    fun freePlayWithSarahInTheHeaderSpeaksHerPackNotTheTtsForEveryIntent() = runBlocking {
        for (intent in freePlayIntents()) {
            val r = rig("phael", FixedWriter("Pulo certeiro."))
            r.facade.startGame(PlayerColor.WHITE) // Jogo livre: sem oponente da jornada, o cabeçalho mostra a Sarah
            r.facade.speak(UtteranceSpec(intent, event = CommentaryEvent.T1))
            settle()
            assertTrue(r.tts.spoken.isEmpty(), "$intent foi para o TTS: ${r.tts.spoken}")
            assertTrue(r.logs.any { it.startsWith("play BORDAO.acerto.2") }, "$intent não tocou o MP3 da Sarah: ${r.logs}")
        }
    }

    @Test
    fun freePlayWithSarahAndNoRecordingStaysTextOnly() = runBlocking {
        val r = rig("phael", FixedWriter("Essa fala ainda não tem áudio."))
        r.facade.startGame(PlayerColor.WHITE)
        r.facade.speak(UtteranceSpec(Intent.PRAISE, event = CommentaryEvent.T1))
        settle()
        assertTrue(r.tts.spoken.isEmpty(), "foi para o TTS: ${r.tts.spoken}")
    }
}
