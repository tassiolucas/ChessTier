package app.chesstier.assets

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engine.EngineNets
import app.chesstier.engine.NetResult
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-REL-11: uma opção ("só Wi-Fi" por padrão) vale para todo download pesado: motor, voz, vídeo. */
class HeavyDownloadGateTest {
    private val settings = AssetSettings(InMemoryKeyValueStore())
    private var onWifi = false
    private val gate = HeavyDownloadGate(settings) { onWifi }

    private val engineManifest = """{"version":1,"base":"https://x.test/","packs":{"sarah":{"tutor":"sarah","files":[{"path":"v1/sarah/intro.mp4","kind":"video","size":10,"sha256":"84d89877f0d4041efb6bf91a16f0248f2fd573e6af05c19f96bedb9f882f7882"}]}}}"""

    private class VoiceSource(val json: String) : VoicePackSource {
        var mp3Fetches = 0
        override suspend fun fetchText(url: String): String? = json
        override suspend fun fetchBytes(url: String): ByteArray? = byteArrayOf(1, 2, 3).also { mp3Fetches++ }
    }

    private class VoiceStore : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = bytes.also { files[name] = it }.let { "/m/$name" }
        override fun pathOf(name: String) = if (name in files) "/m/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private fun voiceJson(): String {
        val h = voiceLineHash("sarah", 1, "oi")
        return """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{"$h":{"id":"SAUDA.oi.1","text":"oi","pack":"base","durationMs":1000,"bytes":3}}}"""
    }

    @Test fun theDefaultIsWifiOnlyAndTheChoiceIsSaved() {
        assertEquals(HeavyDownloadMode.WifiOnly, settings.mode)
        settings.mode = HeavyDownloadMode.WifiAndMobile
        assertEquals(HeavyDownloadMode.WifiAndMobile, AssetSettings(InMemoryKeyValueStore().also { it.putString("assets.heavyMode.v1", "wifi+mobile") }).mode)
        assertEquals(HeavyDownloadMode.WifiOnly, AssetSettings(InMemoryKeyValueStore().also { it.putString("assets.heavyMode.v1", "lixo") }).mode)
    }

    @Test fun onMobileDataWifiOnlyBlocksAndWifiAndMobileAllows() {
        assertFalse(gate.allowed)
        onWifi = true
        assertTrue(gate.allowed)
        onWifi = false
        settings.mode = HeavyDownloadMode.WifiAndMobile
        assertTrue(gate.allowed)
    }

    @Test fun voiceOnMobileDataWithWifiOnlyDownloadsNothingAndStaysTextOnly() = runTest {
        val source = VoiceSource(voiceJson())
        val repo = VoicePackRepository(VoicePackConfig("https://x.test", 1, setOf("sarah")), source, VoiceStore(), CoroutineScope(StandardTestDispatcher(testScheduler)), { gate.allowed })
        repo.prepare("sarah")
        assertEquals(0, source.mp3Fetches, "no MP3 over mobile data")
        assertNull(repo.ensure("oi", "sarah"), "the line stays text only")
        assertTrue(repo.heldForWifi.value)
        settings.mode = HeavyDownloadMode.WifiAndMobile
        assertNotNull(repo.ensure("oi", "sarah"), "allowing mobile data brings the voice")
        assertFalse(repo.heldForWifi.value)
    }

    @Test fun engineNetsOnMobileDataWaitForWifiWithoutFetching() = runTest {
        val src = FakeSource()
        val nets = EngineNets(src, FakeDisk(), { settings.wifiOnly }, { onWifi })
        assertEquals(NetResult.WaitingForWifi, nets.ensure(listOf("maia/1500")))
        assertTrue(src.offsets.isEmpty())
    }

    @Test fun introVideoOnMobileDataIsSkippedNotBlocked() = runTest {
        val src = FakeSource(manifest = engineManifest)
        val store = PackAssetStore(src, FakeDisk(), { settings.wifiOnly }, { onWifi })
        assertNull(store.fetchIntroVideo("sarah"))
        assertTrue(src.offsets.isEmpty())
        settings.mode = HeavyDownloadMode.WifiAndMobile
        assertNotNull(store.fetchIntroVideo("sarah"))
    }
}
