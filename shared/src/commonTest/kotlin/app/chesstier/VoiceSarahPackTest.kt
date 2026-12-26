package app.chesstier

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
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SARAH = "sarah"

private class Net(var online: Boolean = true) : VoicePackSource {
    val files = mutableMapOf<String, ByteArray>()
    val requests = mutableListOf<String>()
    override suspend fun fetchText(url: String): String? = fetchBytes(url)?.decodeToString()
    override suspend fun fetchBytes(url: String): ByteArray? {
        requests += url
        return if (online) files[url.substringAfter("/1/")] else null
    }
}

private class Disk : VoicePackStore {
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

private class Speaker : AudioPlayer {
    val played = mutableListOf<AudioRef>()
    var lastVolume = 1f
    var stops = 0
    private var finish: ((Boolean) -> Unit)? = null
    override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
        played += ref
        finish = onFinished
    }
    override fun stop() {
        stops++
        finish = null
    }
    override fun setVolume(volume: Float) {
        lastVolume = volume
    }
    fun end() = finish?.invoke(true)
    fun fail() = finish?.invoke(false)
}

private class Tts(override val available: Boolean = true) : SpeechEngine {
    val spoken = mutableListOf<String>()
    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        spoken += text
        onDone()
    }
    override fun stop() {}
}

private class Line(val id: String, val text: String, val pack: String, val words: String? = null) {
    val hash = voiceLineHash(SARAH, 1, text)
}

private fun manifestOf(vararg lines: Line): String {
    val body = lines.joinToString(",") {
        """"${it.hash}":{"id":"${it.id}","text":"${it.text}","pack":"${it.pack}","durationMs":1400,"bytes":3,"alignment":"${it.hash}.json","future":true}"""
    }
    return """{"schema":1,"coachId":"$SARAH","voiceVersion":1,"lines":{$body},"packs":{"base":[],"sob-demanda":[]}}"""
}

private fun alignmentOf(vararg words: Triple<String, Double, Double>) =
    """{"words":[${words.joinToString(",") { """{"w":"${it.first}","start":${it.second},"end":${it.third}}""" }}],"durationMs":1400}"""

private val base = Line("BORDAO.acerto.2", "Pulo certeiro.", "base")
private val demand = Line("ADVERSARIO.fraco.1", "Ele cometeu um erro.", "sob-demanda")
private val align = alignmentOf(Triple("Pulo", 0.07, 0.4), Triple("certeiro.", 0.5, 1.1))

private fun net(vararg lines: Line) = Net().apply {
    files["manifest.json"] = manifestOf(*lines).encodeToByteArray()
    for (l in lines) {
        files["${l.hash}.mp3"] = byteArrayOf(1, 2, 3)
        files["${l.hash}.json"] = align.encodeToByteArray()
    }
}

class VoiceManifestV2Test {
    @Test
    fun readsIdPackAndAlignmentAndIgnoresUnknownKeys() {
        val m = assertNotNull(VoicePackManifest.parse(manifestOf(base, demand), SARAH, 1))
        val e = assertNotNull(m.entries[base.hash])
        assertEquals("BORDAO.acerto.2", e.id)
        assertEquals("base", e.pack)
        assertEquals("${base.hash}.json", e.alignment)
        assertEquals(1400L, m.lines[base.hash])
        assertEquals("sob-demanda", m.entries[demand.hash]?.pack)
    }

    @Test
    fun manifestWithoutPackFieldIsAllBase() {
        val old = """{"schema":1,"coachId":"raffi","voiceVersion":1,"lines":{"abc":{"durationMs":900}}}"""
        val e = assertNotNull(VoicePackManifest.parse(old, "raffi", 1)).entries.getValue("abc")
        assertEquals("base", e.pack)
        assertNull(e.alignment)
    }

    @Test
    fun unsafeAlignmentNamesAreDropped() {
        val evil = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{"abc":{"durationMs":9,"alignment":"../../x.json"}}}"""
        assertNull(assertNotNull(VoicePackManifest.parse(evil, SARAH, 1)).entries.getValue("abc").alignment)
    }
}

class VoiceRepositorySarahTest {
    private fun repo(net: Net, disk: Disk, scope: CoroutineScope = TestScope(UnconfinedTestDispatcher())) =
        VoicePackRepository(VoicePackConfig("https://v.test", 1, packCoaches = setOf(SARAH)), net, disk, scope)

    @Test
    fun prefetchDownloadsOnlyTheBasePackWithItsAlignment() = runTest {
        val net = net(base, demand)
        val disk = Disk()
        val r = repo(net, disk)
        r.prepare(SARAH)
        assertTrue("$SARAH/1/${base.hash}.mp3" in disk.files)
        assertTrue("$SARAH/1/${base.hash}.json" in disk.files)
        assertFalse("$SARAH/1/${demand.hash}.mp3" in disk.files)
        assertTrue(net.requests.none { demand.hash in it })
    }

    @Test
    fun lookupCarriesTheAlignmentWords() = runTest {
        val r = repo(net(base), Disk())
        r.prepare(SARAH)
        val ref = assertNotNull(r.lookup(base.text))
        assertEquals(listOf("Pulo", "certeiro."), ref.alignment?.words?.map { it.text })
    }

    @Test
    fun onDemandLineIsFetchedOnlyWhenAsked() = runTest {
        val net = net(base, demand)
        val disk = Disk()
        val r = repo(net, disk)
        r.prepare(SARAH)
        assertNull(r.lookup(demand.text))
        val ref = assertNotNull(r.ensure(demand.text))
        assertEquals("/cache/$SARAH/1/${demand.hash}.mp3", ref.path)
        assertNotNull(r.lookup(demand.text))
    }

    @Test
    fun ensureOfAnUnknownLineNeverHitsTheNetwork() = runTest {
        val net = net(base)
        val r = repo(net, Disk())
        r.prepare(SARAH)
        val before = net.requests.size
        assertNull(r.ensure("Fala que não existe."))
        assertEquals(before, net.requests.size)
    }

    @Test
    fun offlineKeepsTheCachedBaseAndOnDemandFallsToText() = runTest {
        val net = net(base, demand)
        val disk = Disk()
        repo(net, disk).prepare(SARAH)
        net.online = false
        val r = repo(net, disk)
        r.prepare(SARAH)
        assertNotNull(r.lookup(base.text))
        assertNull(r.ensure(demand.text))
    }

    @Test
    fun brokenAlignmentStillPlaysWithoutTheSync() = runTest {
        val net = net(base)
        net.files["${base.hash}.json"] = "garbage".encodeToByteArray()
        val r = repo(net, Disk())
        r.prepare(SARAH)
        val ref = assertNotNull(r.lookup(base.text))
        assertNull(ref.alignment)
    }

    @Test
    fun emptyDownloadIsNotKept() = runTest {
        val net = net(base)
        net.files["${base.hash}.mp3"] = ByteArray(0)
        val disk = Disk()
        repo(net, disk).prepare(SARAH)
        assertFalse("$SARAH/1/${base.hash}.mp3" in disk.files)
    }
}

class SarahSpeechEngineTest {
    private class Rig(val tts: Tts = Tts(), withPack: Boolean = true) {
        val net = net(base, demand).also { it.online = withPack }
        val disk = Disk()
        val player = Speaker()
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, packCoaches = setOf(SARAH)), net, disk, CoroutineScope(Dispatchers.Unconfined))
        val engine = PackSpeechEngine(repo, player, CoroutineScope(Dispatchers.Unconfined))
        val cues = mutableListOf<app.chesstier.speech.SpeechCue?>()
        init {
            engine.setCueListener { cues += it }
            if (withPack) {
                repo.select(SARAH)
                kotlinx.coroutines.runBlocking { repo.prepare(SARAH) }
            } else {
                repo.select(SARAH)
            }
        }
    }

    @Test
    fun playsTheMp3AndPublishesTheCueThenClearsIt() {
        val rig = Rig()
        var done = 0
        rig.engine.speak(base.text, VoiceSpec()) { done++ }
        assertEquals(1, rig.player.played.size)
        val cue = assertNotNull(rig.cues.last())
        assertEquals(base.text, cue.text)
        assertEquals(2, cue.alignment?.words?.size)
        rig.player.end()
        assertEquals(1, done)
        assertNull(rig.cues.last())
        assertTrue(rig.tts.spoken.isEmpty())
    }

    @Test
    fun sarahNeverFallsBackToTheSystemTts() {
        val rig = Rig()
        var done = 0
        rig.engine.speak("Fala que não está no pacote.", VoiceSpec()) { done++ }
        assertEquals(1, done)
        assertTrue(rig.tts.spoken.isEmpty())
        assertTrue(rig.player.played.isEmpty())
        assertTrue(rig.cues.none { it != null })
    }

    @Test
    fun sarahWithoutNetworkOrPackStaysTextOnly() {
        val rig = Rig(withPack = false)
        var done = 0
        rig.engine.speak(base.text, VoiceSpec()) { done++ }
        assertEquals(1, done)
        assertTrue(rig.tts.spoken.isEmpty())
        assertFalse(rig.engine.available)
    }

    @Test
    fun badMp3EndsTheSpeechWithoutTtsAndIsDiscarded() {
        val rig = Rig()
        var done = 0
        rig.engine.speak(base.text, VoiceSpec()) { done++ }
        // O player reporta arquivo ruim: nada de TTS para a Sarah, o arquivo some do cache.
        rig.player.fail()
        assertEquals(1, done)
        assertTrue(rig.tts.spoken.isEmpty())
        assertNull(rig.repo.lookup(base.text))
    }

    @Test
    fun onDemandLineIsDownloadedThenPlayed() {
        val rig = Rig()
        rig.engine.speak(demand.text, VoiceSpec()) {}
        assertEquals(1, rig.player.played.size)
        assertTrue(rig.tts.spoken.isEmpty())
    }

    @Test
    fun otherCoachesWithoutAClipStayTextOnlyWithoutSound() { // AC-VOZ-17
        val player = Speaker()
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, packCoaches = setOf(SARAH)), Net(), Disk(), CoroutineScope(Dispatchers.Unconfined))
        repo.select("raffi")
        val engine = PackSpeechEngine(repo, player, CoroutineScope(Dispatchers.Unconfined))
        var done = 0
        engine.speak("Oi.", VoiceSpec()) { done++ }
        assertTrue(player.played.isEmpty())
        assertEquals(1, done)
    }

    @Test
    fun volumeFromTheVoiceSpecReachesThePlayer() {
        val rig = Rig()
        rig.engine.speak(base.text, VoiceSpec(volume = 0.4f)) {}
        assertEquals(0.4f, rig.player.lastVolume)
    }

    @Test
    fun aNewSpeechCutsThePreviousOneAndItsCue() {
        val rig = Rig()
        rig.engine.speak(base.text, VoiceSpec()) {}
        rig.engine.speak(demand.text, VoiceSpec()) {}
        assertEquals(demand.text, rig.cues.last()?.text)
        assertEquals(2, rig.player.played.size)
    }
}

class SpeechQueueBackgroundTest {
    private class Recorder : SpeechEngine {
        override val available = true
        val spoken = mutableListOf<String>()
        var stops = 0
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            spoken += text
        }
        override fun stop() {
            stops++
        }
    }

    @Test
    fun backgroundCutsTheSpeechAndDropsNewOnesUntilForegroundAgain() = runTest {
        val engine = Recorder()
        val q = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined))
        q.speak("Primeira fala.")
        assertEquals(listOf("Primeira fala."), engine.spoken)
        q.setForeground(false)
        assertEquals(1, engine.stops)
        assertFalse(q.speaking.value)
        q.speak("Em segundo plano.")
        assertEquals(1, engine.spoken.size)
        q.setForeground(true)
        q.speak("De volta.")
        assertEquals(listOf("Primeira fala.", "De volta."), engine.spoken)
    }

    @Test
    fun volumeIsPassedWithEveryVoiceSpec() = runTest {
        val seen = mutableListOf<Float>()
        val engine = object : SpeechEngine {
            override val available = true
            override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
                seen += voice.volume
            }
            override fun stop() {}
        }
        val q = SpeechQueue(engine, CoroutineScope(Dispatchers.Unconfined))
        q.setVolume(0.5f)
        q.speak("Oi.")
        assertEquals(listOf(0.5f), seen)
    }
}
