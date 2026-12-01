package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.game.PlayerColor
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A fachada liga a voz da Sarah: prefetch ao entrar na partida, segundo plano e a opção de mostrar o texto todo. */
class VoiceFacadeTest {
    private class Net : VoicePackSource {
        val manifestFetches = mutableListOf<String>()
        override suspend fun fetchText(url: String): String? {
            if (url.endsWith("manifest.json")) manifestFetches += url
            return null
        }
        override suspend fun fetchBytes(url: String): ByteArray? = null
    }

    private object NoStore : VoicePackStore {
        override fun read(name: String): ByteArray? = null
        override fun write(name: String, bytes: ByteArray): String? = null
        override fun pathOf(name: String): String? = null
        override fun delete(name: String) {}
    }

    private class Recorder : SpeechEngine {
        override val available = true
        val spoken = mutableListOf<String>()
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            spoken += text
        }
        override fun stop() {}
    }

    private class Writer : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = "Vamos jogar."
    }

    private fun rig(): Triple<TrainingFacade, Net, Recorder> {
        val net = Net()
        val engine = Recorder()
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1), net, NoStore, CoroutineScope(Dispatchers.Unconfined))
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = TrainingFacade(
            random = Random(1),
            board = MockChessnutBoard(),
            analyst = MaterialAnalysisEngine(1),
            progress = progress,
            writer = Writer(),
            speech = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined)),
            voicePack = repo,
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        return Triple(facade, net, engine)
    }

    @Test
    fun enteringAGameRetriesThePrefetchOfTheCurrentTutor() = runTest {
        val (facade, net, _) = rig()
        facade.initialize()
        val afterInit = net.manifestFetches.size
        facade.startGame(PlayerColor.WHITE)
        assertTrue(net.manifestFetches.size > afterInit, "o prefetch deveria rodar de novo ao iniciar a partida")
    }

    private suspend fun spokenAfterStart(facade: TrainingFacade, engine: Recorder): List<String> {
        facade.startGame(PlayerColor.WHITE)
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(5_000) { while (facade.coachFeed.value.isEmpty()) kotlinx.coroutines.delay(20) }
            kotlinx.coroutines.delay(100)
        }
        return engine.spoken.toList()
    }

    @Test
    fun inTheForegroundTheCoachSpeaksTheGreeting() = runTest {
        val (facade, _, engine) = rig()
        facade.initialize()
        assertEquals(listOf("Vamos jogar."), spokenAfterStart(facade, engine))
    }

    @Test
    fun inTheBackgroundTheTextShowsButNothingPlays() = runTest {
        val (facade, _, engine) = rig()
        facade.initialize()
        facade.onAppBackground()
        assertTrue(spokenAfterStart(facade, engine).isEmpty())
        assertEquals("Vamos jogar.", facade.coachFeed.value.first())
    }

    @Test
    fun showFullTextAtOnceIsSavedInTheProfile() = runTest {
        val (facade, _, _) = rig()
        facade.initialize()
        assertFalse(facade.profile.value.showFullTextAtOnce)
        facade.setShowFullTextAtOnce(true)
        assertTrue(facade.profile.value.showFullTextAtOnce)
        assertTrue(PlayerProfile().copy(showFullTextAtOnce = true).showFullTextAtOnce)
    }

    @Test
    fun enteringTheTutorFloorOrTrailRetriesThePrefetchOfThatTutorOnly() = runTest {
        val (facade, net, _) = rig()
        facade.initialize()
        val tutor = facade.profile.value.coachId
        val afterInit = net.manifestFetches.size
        facade.prefetchTutorVoice("outro-tutor")
        assertEquals(afterInit, net.manifestFetches.size, "outro tutor não é a voz escolhida")
        facade.prefetchTutorVoice(tutor)
        assertTrue(net.manifestFetches.size > afterInit, "entrar no andar/trilha do tutor refaz o prefetch")
    }

    @Test
    fun aLessonLineGoesThroughTheSameVoiceQueueWithoutTouchingTheCoachFeed() = runTest {
        val (facade, _, engine) = rig()
        facade.initialize()
        val feed = facade.coachFeed.value
        facade.speakLesson("Este é o tabuleiro.")
        kotlinx.coroutines.withContext(Dispatchers.Default) { kotlinx.coroutines.delay(150) }
        assertEquals(listOf("Este é o tabuleiro."), engine.spoken)
        assertEquals(feed, facade.coachFeed.value)
    }

    @Test
    fun aLessonLineRespectsMuteAndBackground() = runTest {
        val (facade, _, engine) = rig()
        facade.initialize()
        facade.setMuted(true)
        facade.speakLesson("Muda.")
        facade.setMuted(false)
        facade.onAppBackground()
        facade.speakLesson("Segundo plano.")
        kotlinx.coroutines.withContext(Dispatchers.Default) { kotlinx.coroutines.delay(150) }
        assertTrue(engine.spoken.isEmpty(), "falou: ${engine.spoken}")
    }
}
