package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.PlayerProfile
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackManifest
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.sha256Hex
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeSource(
    var manifest: String? = null,
    val mp3: MutableMap<String, ByteArray> = mutableMapOf(),
) : VoicePackSource {
    var online = true
    val requests = mutableListOf<String>()
    override suspend fun fetchText(url: String): String? {
        requests += url
        return if (online) manifest else null
    }

    override suspend fun fetchBytes(url: String): ByteArray? {
        requests += url
        return if (online) mp3[url.substringAfterLast('/')] else null
    }
}

private class FakeStore : VoicePackStore {
    val files = mutableMapOf<String, ByteArray>()
    override fun read(name: String) = files[name]
    override fun write(name: String, bytes: ByteArray): String? {
        files[name] = bytes
        return "/cache/$name"
    }

    override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
    override fun delete(name: String) {
        files.remove(name)
    }
}

private class FakePlayer(var succeeds: Boolean = true) : AudioPlayer {
    val played = mutableListOf<AudioRef>()
    var stops = 0
    private var finish: ((Boolean) -> Unit)? = null
    override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
        played += ref
        finish = onFinished
        if (!succeeds) onFinished(false)
    }

    override fun stop() {
        stops++
        finish = null
    }

    fun end() = finish?.invoke(true)
}

private fun manifestJson(coachId: String, version: Int, vararg texts: String, schema: Int = 1): String {
    val lines = texts.joinToString(",") { """"${voiceLineHash(coachId, version, it)}":{"text":"$it","durationMs":1200,"future":1}""" }
    return """{"schema":$schema,"coachId":"$coachId","voiceVersion":$version,"lines":{$lines}}"""
}

private fun mp3Of(coachId: String, version: Int, text: String) =
    voiceLineHash(coachId, version, text) + ".mp3" to byteArrayOf(1, 2, 3)

class VoicePackHashTest {
    @Test
    fun sha256MatchesKnownVectors() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256Hex(ByteArray(0)))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256Hex("abc".encodeToByteArray()))
    }

    @Test
    fun lineHashMatchesTheContractVector() {
        assertEquals("c016c561956900daa92b5201ae6ff4c065d959af27e6a4a38a8b350f6ccd086b", voiceLineHash("sarah", 1, "Boa partida!"))
    }

    @Test
    fun manifestBoundaryRejectsBadInput() {
        val ok = manifestJson("raffi", 1, "Oi.")
        assertNotNull(VoicePackManifest.parse(ok, "raffi", 1))
        assertNull(VoicePackManifest.parse(ok, "carol", 1), "coach diferente")
        assertNull(VoicePackManifest.parse(ok, "raffi", 2), "versão diferente")
        assertNull(VoicePackManifest.parse(manifestJson("raffi", 1, "Oi.", schema = 2), "raffi", 1), "schema desconhecido")
        assertNull(VoicePackManifest.parse("{not json", "raffi", 1))
        assertNull(VoicePackManifest.parse("", "raffi", 1))
    }
}

class VoicePackRepositoryTest {
    private val text = "Boa partida!"

    private fun repo(source: FakeSource, store: FakeStore, baseUrl: String = "https://cdn.test/packs/") =
        VoicePackRepository(VoicePackConfig(baseUrl), source, store, CoroutineScope(Dispatchers.Unconfined))

    private fun source() = FakeSource(manifestJson("raffi", 1, text), mutableMapOf(mp3Of("raffi", 1, text)))

    @Test
    fun downloadsManifestAndMp3ThenLooksUpByCleanText() = runTest {
        val src = source()
        val repo = repo(src, FakeStore())
        repo.prepare("raffi")
        assertTrue(src.requests.first().startsWith("https://cdn.test/packs/raffi/1/manifest.json"))
        assertTrue(repo.isActive("raffi"))
        assertFalse(repo.isActive("carol"))
        assertNotNull(repo.lookup(text))
        assertNull(repo.lookup("Outra fala."))
    }

    @Test
    fun offlineAfterFirstRunPlaysFromCache() = runTest {
        val store = FakeStore()
        repo(source(), store).prepare("raffi")
        val offline = source().also { it.online = false }
        val second = repo(offline, store)
        second.prepare("raffi")
        assertNotNull(second.lookup(text))
        assertEquals(1, offline.requests.size, "só tentou o manifest; os MP3 já estavam em disco")
    }

    @Test
    fun cachedMp3IsNotDownloadedAgain() = runTest {
        val store = FakeStore()
        repo(source(), store).prepare("raffi")
        val again = source()
        repo(again, store).prepare("raffi")
        assertEquals(1, again.requests.size)
    }

    @Test
    fun badManifestMeansNoPack() = runTest {
        val src = FakeSource("{broken", mutableMapOf(mp3Of("raffi", 1, text)))
        val repo = repo(src, FakeStore())
        repo.prepare("raffi")
        assertFalse(repo.isActive("raffi"))
        assertNull(repo.lookup(text))
    }

    @Test
    fun missingMp3MeansNoAudioForThatLine() = runTest {
        val repo = repo(FakeSource(manifestJson("raffi", 1, text)), FakeStore())
        repo.prepare("raffi")
        assertTrue(repo.isActive("raffi"))
        assertNull(repo.lookup(text))
    }

    @Test
    fun emptyBaseUrlDisablesThePackAndNeverTouchesTheNetwork() = runTest {
        val src = source()
        val repo = repo(src, FakeStore(), baseUrl = "")
        repo.prepare("raffi")
        repo.select("raffi")
        assertTrue(src.requests.isEmpty())
        assertFalse(repo.isActive("raffi"))
    }

    @Test
    fun discardForcesANewDownload() = runTest {
        val src = source()
        val store = FakeStore()
        val repo = repo(src, store)
        repo.prepare("raffi")
        repo.discard(text)
        assertNull(repo.lookup(text))
        repo.prepare("raffi")
        assertNotNull(repo.lookup(text))
    }
}

class PackSpeechEngineTest {
    private val text = "Boa partida!"

    private suspend fun ready(player: FakePlayer = FakePlayer()): Pair<PackSpeechEngine, FakePlayer> {
        val repo = VoicePackRepository(
            VoicePackConfig("https://cdn.test"),
            FakeSource(manifestJson("raffi", 1, text), mutableMapOf(mp3Of("raffi", 1, text))),
            FakeStore(),
            CoroutineScope(Dispatchers.Unconfined),
        )
        repo.prepare("raffi")
        return PackSpeechEngine(repo, player) to player
    }

    @Test
    fun lineInThePackPlaysTheMp3AndSignalsDone() = runTest {
        val (engine, player) = ready()
        var done = 0
        engine.speak(text, VoiceSpec()) { done++ }
        assertEquals(1, player.played.size)
        player.end()
        assertEquals(1, done)
    }

    @Test
    fun lineMissingFromThePackStaysTextOnlyWithoutSound() = runTest {
        val (engine, player) = ready()
        var done = 0
        engine.speak("Mova o cavalo para f3.", VoiceSpec()) { done++ }
        assertTrue(player.played.isEmpty(), "AC-VOZ-17: sem clipe, nenhum som")
        assertEquals(1, done)
    }

    @Test
    fun corruptMp3StaysTextOnlyAndIsDiscarded() = runTest {
        val (engine, player) = ready(FakePlayer(succeeds = false))
        var done = 0
        engine.speak(text, VoiceSpec()) { done++ }
        assertEquals(1, done)
        // O arquivo ruim saiu do cache: a próxima vez nem tenta tocar (só texto).
        engine.speak(text, VoiceSpec()) { }
        assertEquals(1, player.played.size)
    }

    @Test
    fun cutPlaybackDoesNotRepeatTheLine() = runTest {
        val (engine, player) = ready()
        engine.speak(text, VoiceSpec()) { }
        engine.stop()
        assertTrue(player.stops >= 1)
    }

    @Test
    fun withoutAnyPackTheEngineIsNotAvailable() = runTest {
        val repo = VoicePackRepository(VoicePackConfig(""), FakeSource(), FakeStore(), CoroutineScope(Dispatchers.Unconfined))
        val engine = PackSpeechEngine(repo, FakePlayer())
        assertFalse(engine.available, "sem pacote não há voz: não existe TTS de reserva (AC-VOZ-17)")
    }
}

/** Fase 1 da #95: com a voz do pacote ativa, o balão mostra exatamente o texto cuja chave de áudio é consultada. */
class VoicePackBalloonTest {
    private val spoken = "Boa partida!"

    private class NameAwareWriter : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? =
            ctx.addressName?.let { "Boa partida, $it!" } ?: "Boa partida!"
    }

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    private suspend fun play(coachId: String, muted: Boolean, withPack: Boolean, online: Boolean = true): Pair<List<String>, FakePlayer> {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(PlayerProfile(name = "Ana", coachId = coachId, voiceMuted = muted))
        val player = FakePlayer()
        val repo = VoicePackRepository(
            VoicePackConfig(if (withPack) "https://cdn.test" else ""),
            FakeSource(manifestJson(coachId, 1, spoken), mutableMapOf(mp3Of(coachId, 1, spoken))).also { it.online = online },
            FakeStore(),
            CoroutineScope(Dispatchers.Unconfined),
        )
        val facade = TrainingFacade(
            random = Random(1),
            board = MockChessnutBoard(),
            analyst = MaterialAnalysisEngine(1),
            progress = progress,
            writer = NameAwareWriter(),
            speech = SpeechQueue(PackSpeechEngine(repo, player)),
            voicePack = repo,
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        facade.initialize()
        facade.startGame(PlayerColor.WHITE)
        real {
            while (facade.coachFeed.value.none { it.startsWith("Boa partida") }) delay(20)
            if (!muted && withPack && online) while (player.played.isEmpty()) delay(20)
        }
        return facade.coachFeed.value to player
    }

    @Test
    fun balloonTextIsTheTextWhoseAudioKeyIsLookedUp() = runTest {
        // AC-VOZ-07 / #690: a voz é do personagem em cena (andar 1 = Sarah), não do coach antigo do perfil.
        val (feed, player) = play("sarah", muted = false, withPack = true)
        assertTrue(spoken in feed, "o balão não leva o nome: $feed")
        assertEquals(1, player.played.count { it.path.endsWith(voiceLineHash("sarah", 1, spoken) + ".mp3") })
    }

    @Test
    fun withVoiceMutedTheNameStaysInTheBalloon() = runTest {
        val (feed, player) = play("raffi", muted = true, withPack = true)
        assertTrue("Boa partida, Ana!" in feed, "$feed")
        assertTrue(player.played.isEmpty())
    }

    @Test
    fun coachWithoutPackKeepsTheName() = runTest {
        val (feed, _) = play("carol", muted = false, withPack = false)
        assertTrue("Boa partida, Ana!" in feed, "$feed")
    }

    @Test
    fun packConfiguredButManifestNotLoadedKeepsTheNameAndStaysSilent() = runTest {
        val (feed, player) = play("raffi", muted = false, withPack = true, online = false)
        assertTrue("Boa partida, Ana!" in feed, "$feed")
        assertTrue(player.played.isEmpty())
        real { delay(300) }
        assertTrue(player.played.isEmpty(), "AC-VOZ-17: sem clipe, nenhum som")
    }
}
