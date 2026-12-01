package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.qa.DebugSeed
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

private const val CLIP = "859d8bb3fdac2f077bb4200a0ecb3eccd4261473658fbf09a0b357dc7e106c01"
private const val SARAH_PACK = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{
"$CLIP":{"id":"BORDAO.acerto.2","text":"Pulo certeiro.","pack":"base","durationMs":1584,"bytes":10}}}"""

/**
 * AC-VOZ-07 / #686 e #690: a voz é do personagem em cena (cabeçalho). Andar 1 = Sarah, 3 = Carol, 5 = Lygia.
 * Só a Sarah tem pacote: Carol e Lygia nunca tocam o clipe dela, qualquer que seja o coach do perfil (sarah migrado ou phael antigo).
 */
class VoiceOwnerInSceneTest {
    private class Net : VoicePackSource {
        override suspend fun fetchText(url: String): String? = if (url.endsWith("/sarah/1/manifest.json")) SARAH_PACK else null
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
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private class StubEngine : ChessEngine {
        override suspend fun start(settings: EngineSettings) {}
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame): Move = Move.fromUci("e7e5")!!
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
    }

    private class FixedWriter(val text: String) : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = text
    }

    /** Log do motor depois de uma fala do coach com [coach] no perfil e o [floor] em cena. */
    private fun logFor(coach: String, floor: Int): List<String> = runBlocking {
        val logs = mutableListOf<String>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, ttsFreeCoaches = setOf("sarah")), Net(), Disk(), scope)
        val engine = PackSpeechEngine(Tts(), repo, Player(), scope) { logs += it }
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(PlayerProfile().copy(coachId = coach))
        progress.saveJourney(DebugSeed.journeyAt(floor))
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = progress,
            speech = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined)), voicePack = repo,
            engine = StubEngine(), writer = FixedWriter("Pulo certeiro."),
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        facade.initialize()
        repo.prepare("sarah")
        facade.startGame(PlayerColor.WHITE)
        facade.speak(UtteranceSpec(Intent.PRAISE, event = CommentaryEvent.T1))
        withContext(Dispatchers.Default) { delay(200) }
        logs
    }

    private fun owner(log: List<String>) = log.lastOrNull { it.startsWith("fala ") }?.substringAfter("owner=")?.substringBefore(' ')

    @Test
    fun theOwnerInTheLogIsTheCharacterOnStageForEveryFloorAndProfile() {
        for (coach in listOf("sarah", "phael")) {
            for ((floor, who) in listOf(1 to "sarah", 3 to "carol", 5 to "lygia")) {
                val log = logFor(coach, floor)
                if (who == "sarah") {
                    assertEquals("sarah", owner(log), "andar $floor, perfil $coach: $log")
                    assertTrue(log.any { it.startsWith("play BORDAO.acerto.2") }, "Sarah em cena sem o clipe dela (perfil $coach): $log")
                } else if (coach == "sarah") {
                    // perfil migrado para a Sarah: quem está em cena é a Carol/Lygia, nunca o clipe da Sarah
                    assertEquals(who, owner(log), "andar $floor, perfil $coach: $log")
                    assertTrue(log.none { it.startsWith("play ") }, "andar $floor tocou clipe da Sarah: $log")
                } else {
                    // perfil antigo (phael) nos andares sem pacote: a voz é a do personagem em cena (AC-VOZ-07 / #690), nunca o phael nem o clipe da Sarah
                    assertEquals(who, owner(log), "andar $floor, perfil $coach: fala com a voz de outro personagem: $log")
                    assertTrue(log.none { it.startsWith("play ") }, "andar $floor, perfil $coach tocou clipe da Sarah: $log")
                }
            }
        }
    }
}
