package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.review.KeyMoment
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
import app.chesstier.ui.createDefaultCoachWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * O perfil antigo (coachId phael) numa partida do Jogo livre, com o facade montado como o `AndroidFacade` monta (#665):
 * perfil carregado do store, `PackSpeechEngine` (com um TTS que existe, como no aparelho) dentro do `SpeechQueue`,
 * redator real (`createDefaultCoachWriter`: catálogo e banco de frases do app) e o pacote da Sarah em disco.
 * Rede como a do app: phael/1 em 404. Todas as falas passam pelo diretor (`speak`/`say`), sem atalho de teste.
 */
class AppFacadeVoiceWalkTest {
    private val manifest = File("../shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json").readText()
    private val sizes = Regex(""""([0-9a-f]{8,})"\s*:\s*\{[^}]*?"bytes"\s*:\s*(\d+)""").findAll(manifest).associate { it.groupValues[1] to it.groupValues[2].toInt() }

    private class Net(val manifest: String, val sizes: Map<String, Int>, val latencyMs: Long = 0) : VoicePackSource {
        override suspend fun fetchText(url: String): String? = if (url.endsWith("/sarah/$SARAH_VOICE_VERSION/manifest.json")) manifest else null
        override suspend fun fetchBytes(url: String): ByteArray? = when {
            true.also { if (latencyMs > 0) delay(latencyMs) } && "/phael/" in url -> null
            url.endsWith(".mp3") -> ByteArray(sizes[url.substringAfterLast('/').removeSuffix(".mp3")] ?: 10) { 1 }
            else -> ByteArray(10) { 1 }
        }
    }

    private class Disk : VoicePackStore {
        val files = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (files.containsKey(name)) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Player : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) = onFinished(true)
        override fun stop() {}
    }

    /** O TTS do aparelho existe (available = true) e conta o que foi falado por ele: a Sarah nunca pode cair aqui. */
    private class DeviceTts : SpeechEngine {
        val spoken = CopyOnWriteArrayList<String>()
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text; onDone() }
        override fun stop() {}
    }

    private class Replies(vararg moves: String) : ChessEngine {
        private val q = ArrayDeque(moves.toList())
        override suspend fun start(settings: EngineSettings) {}
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame) = Move.fromUci(q.removeFirst())!!
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
    }

    private class App(val facade: TrainingFacade, val repo: VoicePackRepository, val logs: CopyOnWriteArrayList<String>, val tts: DeviceTts) {
        val teachingContinue = app.chesstier.coach.director.TeachingChoice.CONTINUE
    }

    /** Monta como o AndroidFacade: mesmo repositório, mesma cadeia de motores, mesmo redator; só rede, disco e player são falsos. */
    private fun buildApp(scope: CoroutineScope, greeted: Boolean = true, latencyMs: Long = 0): App {
        val logs = CopyOnWriteArrayList<String>()
        val tts = DeviceTts()
        val repo = VoicePackRepository(VoicePackConfig(baseUrl = "https://v.test", ttsFreeCoaches = setOf("sarah"), voiceVersions = mapOf("sarah" to SARAH_VOICE_VERSION)), Net(manifest, sizes, latencyMs), Disk(), scope)
        val speech = SpeechQueue(PackSpeechEngine(tts, repo, Player(), scope) { logs += it }, scope, log = { logs += it })
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        runBlocking {
            progress.saveProfile(PlayerProfile().copy(coachId = "phael", gamesPlayed = if (greeted) 3 else 0))
            if (greeted) progress.markTutorGreeted("phael")
        }
        val facade = TrainingFacade(
            board = MockChessnutBoard(),
            engine = Replies("e7e5", "d8h4"),
            progress = progress,
            speech = speech,
            voicePack = repo,
            writer = createDefaultCoachWriter(Random.Default),
            random = Random(1),
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        return App(facade, repo, logs, tts)
    }

    /** Prazo duro: se o facade travar, o teste falha mostrando o log de voz e o passo em que parou. */
    private fun walk(body: suspend (CoroutineScope, Steps) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val steps = Steps()
        try {
            runBlocking {
                try {
                    kotlinx.coroutines.withTimeout(90_000) { scope.async { body(scope, steps) }.await() }
                } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                    throw AssertionError("travou no passo '${steps.now}'\n${steps.app?.logs?.joinToString("\n")}")
                }
            }
        } finally {
            scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        }
    }

    private class Steps { var now = "início"; var app: App? = null }

    private suspend fun App.waitPrefetch() {
        val until = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < until && (repo.loadingPack || logs.none { it.contains("prefetch de sarah") })) delay(50)
        delay(500)
    }

    private suspend fun App.waitFor(prefix: String, ms: Long = 10_000): Boolean {
        val until = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < until) {
            if (logs.any { it.startsWith(prefix) }) return true
            delay(50)
        }
        return false
    }

    /** Mate do bobo pelo diretor: abertura, ensino, erro e fim. Toda fala com id do catálogo tem de sair pelo pacote da Sarah. */
    private suspend fun App.playFoolsMate(scope: CoroutineScope, st: Steps) {
        st.now = "startGame"; facade.startGame(PlayerColor.WHITE)
        st.now = "abertura"; waitFor("fala owner=sarah ids=PARTIDA.inicio")
        st.now = "f2f3"; facade.simulateUci("f2f3")
        // O g4 deixa o mate: o momento de ensino abre e segura o lance até a pessoa escolher "seguir jogando".
        st.now = "g2g4"; scope.async { facade.simulateUci("g2g4") }
        st.now = "ensino"; kotlinx.coroutines.withTimeout(20_000) { facade.teaching.first { it != null } }
        delay(1_500) // a fala do erro e do ensino toca antes da escolha
        facade.resolveTeaching(teachingContinue)
        st.now = "fim"
        // O diretor fecha com o FIM ou, conforme o sorteio, direto com a revisão da partida.
        val until = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < until && logs.none { it.startsWith("fala owner=sarah ids=FIM.") || it.startsWith("fala owner=sarah ids=REVISAO.") }) delay(50)
        val ended = logs.any { it.startsWith("fala owner=sarah ids=FIM.") || it.startsWith("fala owner=sarah ids=REVISAO.") }
        delay(1_500)
        val report = logs.joinToString("\n")
        assertTrue(ended, "o fim da partida não falou com o id da Sarah:\n$report")
        val speeches = logs.filter { it.startsWith("fala ") && " ids=- " !in it }
        assertTrue(speeches.isNotEmpty(), "nenhuma linha de fala no log:\n$report")
        speeches.forEach { assertTrue("motor=pack" in it, "fala com id sem o pacote da Sarah: $it\n$report") }
        assertEquals(emptyList(), tts.spoken.toList(), "a Sarah caiu no TTS do aparelho:\n$report")
    }

    @Test
    fun aFullFreePlayGameOfTheOldProfileSpeaksOnlyWithTheSarahPack() = walk { scope, st ->
        val app = buildApp(scope).also { st.app = it }
        st.now = "initialize"; app.facade.initialize()
        st.now = "prefetch"; app.waitPrefetch()
        app.playFoolsMate(scope, st)
    }

    /** Cache frio: o app acabou de abrir, o lote de ~440 MP3 está baixando e a pessoa já joga (o walk do QA no emulador). */
    @Test
    fun aGameRightAfterOpeningTheAppOnAColdCacheStillSpeaksWithTheSarahPack() = walk { scope, st ->
        val app = buildApp(scope, latencyMs = 40).also { st.app = it }
        st.now = "initialize"; app.facade.initialize()
        st.now = "manifest"; app.waitFor("fala owner=sarah ids=MAPA.volta")
        app.playFoolsMate(scope, st)
    }

    @Test
    fun theReviewOfTheOldProfileSpeaksWithTheSarahPack() = walk { scope, st ->
        val app = buildApp(scope).also { st.app = it }
        st.now = "initialize"; app.facade.initialize()
        st.now = "prefetch"; app.waitPrefetch()
        st.now = "revisão"
        val moment = KeyMoment(
            ply = 9, san = "Qg4", uci = "d1g4", byPlayer = true, fenBefore = ChessGame.STARTING_FEN, bestUci = "g1f3", bestSan = "Nf3",
            quality = "BLUNDER", playerWinBefore = 80.0, playerWinAfter = 30.0,
        )
        assertTrue(app.facade.openReview(GameRecord(summary = "", keyMoments = listOf(moment))), "a revisão não abriu")
        val played = app.waitFor("play REV.")
        val report = app.logs.joinToString("\n")
        assertTrue(played, "a revisão ficou muda:\n$report")
        assertEquals(emptyList(), app.tts.spoken.toList(), "a Sarah caiu no TTS do aparelho:\n$report")
    }

    /**
     * AC-VOZ-04 (primeira fala e primeiros balões com voz, cache frio), AC-VOZ-11 (nenhuma saudação pelo TTS) e AC-VOZ-01
     * (zero fala da Sarah por TTS): é o equivalente desktop dos roteiros `.maestro/ac-voz-04|11|01.yaml`, que o gate do
     * Android deixou de rodar (docs/qa/gate-android.md). Critério do livro: nas 4 primeiras linhas `fala owner=sarah` há
     * `motor=pack` e `play`, sem `miss`, e a primeira fala do log não usa `motor=tts`.
     * O que só o aparelho prova (o MP3 saindo do alto-falante) fica com o gate-android: uma fala gravada da Sarah.
     */
    @Test
    fun theFirstFourSarahSpeechesOnAColdCacheArePackAudioNeverTtsAndNeverAMiss() = walk { scope, st ->
        val app = buildApp(scope, latencyMs = 40).also { st.app = it }
        st.now = "initialize"; app.facade.initialize()
        st.now = "manifest"; app.waitFor("fala owner=sarah ids=MAPA.volta")
        app.playFoolsMate(scope, st)
        val report = app.logs.joinToString("\n")
        val sarah = app.logs.filter { it.startsWith("fala owner=sarah") }
        assertTrue(sarah.size >= 4, "menos de 4 falas da Sarah no log:\n$report")
        sarah.take(4).forEach { assertTrue("motor=pack" in it, "AC-VOZ-04: fala sem o pacote: $it\n$report") }
        assertTrue(app.logs.count { it.startsWith("play ") } >= 4, "AC-VOZ-04: menos de 4 play no log:\n$report")
        assertEquals(emptyList(), app.logs.filter { it.startsWith("miss ") }, "AC-VOZ-04: fala caiu em miss:\n$report")
        assertTrue("motor=tts" !in app.logs.first { it.startsWith("fala ") }, "AC-VOZ-11: a primeira fala saiu pelo TTS:\n$report")
        assertEquals(emptyList(), sarah.filter { "motor=tts" in it }, "AC-VOZ-01: fala da Sarah pelo TTS:\n$report")
        assertEquals(emptyList(), app.tts.spoken.toList(), "AC-VOZ-01: o TTS do aparelho falou:\n$report")
    }
}
