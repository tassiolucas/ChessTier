package app.chesstier

import app.chesstier.assets.AssetManifest
import app.chesstier.assets.AssetSink
import app.chesstier.assets.KtorAssetSource
import app.chesstier.assets.R2Hosts
import app.chesstier.speech.pack.KtorVoicePackSource
import app.chesstier.speech.pack.VoiceNetPolicy
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackManifest
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Migração do bucket chesstier-videos para chesstier-content (mesmas chaves; pedido do Tássio, 02/12/2026).
 * Relacionados: AC-VOZ-06 (voz baixada da R2) e AC-REL-10 (assets pesados na R2). Sem AC próprio no livro.
 */
class R2HostMigrationTest {
    private val new = "https://pub-8c0c94397695464aaca3878ae54a5c04.r2.dev"
    private val old = "https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev"

    private val sarah2 = """{"schema":1,"coachId":"sarah","voiceVersion":2,"generatedAt":"2026-11-30T01:49:03Z","lines":{}}"""

    private class MemStore : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? { files[name] = bytes; return "/c/$name" }
        override fun pathOf(name: String) = if (name in files) "/c/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private class Sink : AssetSink {
        val bytes = StringBuilder()
        override fun begin(resumed: Boolean) {}
        override fun write(bytes: ByteArray) { this.bytes.append(bytes.decodeToString()) }
    }

    @Test fun urlsAreBuiltOnTheNewHost() {
        assertEquals("$new/assets.json", KtorAssetSource.MANIFEST_URL)
        assertEquals(new, R2Hosts.CURRENT)
        assertTrue(File("../composeApp/build.gradle.kts").readText().lines().single { "val voiceBaseUrl =" in it }.contains("?: \"$new\""))
    }

    @Test fun sarah2ManifestIsResolvedOnTheNewUrl() = runTest {
        val requested = mutableListOf<String>()
        val http = HttpClient(MockEngine { req -> requested += req.url.toString(); respond(sarah2) })
        val store = MemStore()
        val repo = VoicePackRepository(
            VoicePackConfig(baseUrl = R2Hosts.CURRENT, voiceVersions = mapOf("sarah" to 2)), KtorVoicePackSource(http), store,
            CoroutineScope(Dispatchers.Unconfined),
        )
        repo.prepare("sarah")
        assertEquals("$new/sarah/2/manifest.json", requested.first())
        assertNotNull(VoicePackManifest.parse(store.files.getValue("sarah/2/manifest.json").decodeToString(), "sarah", 2))
    }

    @Test fun voiceFallsBackToTheOldHostForOneVersion() = runTest {
        val requested = mutableListOf<String>()
        val http = HttpClient(MockEngine { req ->
            requested += req.url.toString()
            if (req.url.toString().startsWith(new)) respond("", HttpStatusCode.NotFound) else respond(sarah2)
        })
        val got = KtorVoicePackSource(http, VoiceNetPolicy()).fetchText("$new/sarah/2/manifest.json")
        assertEquals(sarah2, got)
        assertEquals(listOf("$new/sarah/2/manifest.json", "$old/sarah/2/manifest.json"), requested)
    }

    @Test fun assetManifestAndFilesFallBackToTheOldHost() = runTest {
        val http = HttpClient(MockEngine { req ->
            if (req.url.toString().startsWith(new)) respond("", HttpStatusCode.NotFound) else respond("conteudo")
        })
        val src = KtorAssetSource(http)
        assertEquals("conteudo", src.manifest())
        val sink = Sink()
        assertTrue(src.fetch("$new/v1/sarah/intro.mp4", 0, sink))
        assertEquals("conteudo", sink.bytes.toString())
    }

    @Test fun nonR2UrlsHaveNoFallbackAndPublishedLegacyBaseMovesToTheNewHost() {
        assertNull(R2Hosts.legacyOf("https://example.com/x"))
        val json = """{"version":1,"base":"$old/","packs":{}}"""
        assertEquals("$new/", AssetManifest.parse(json)!!.base)
    }
}
