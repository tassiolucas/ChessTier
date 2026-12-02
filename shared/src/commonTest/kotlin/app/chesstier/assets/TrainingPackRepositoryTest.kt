package app.chesstier.assets

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val PATH = "v1/training/openings/italian.json"
private val V1 = """{"v":1}""".encodeToByteArray()
private val V2 = """{"v":2,"x":"novo"}""".encodeToByteArray()

private fun manifest(body: ByteArray, version: Int, sha: String = sha256Hex(body)) =
    """{"version":1,"base":"https://x.test/","packs":{},"training":{"openings/italian":{"version":$version,"path":"$PATH","size":${body.size},"sha256":"$sha"}}}"""

private class TrainingSource(var manifest: String?, var body: ByteArray, var reachable: Boolean = true) : AssetSource {
    var fetches = 0
    val urls = mutableListOf<String>()
    override suspend fun manifest() = manifest
    override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean {
        fetches++; urls += url
        if (!reachable) return false
        sink.begin(resumed = false); sink.write(body); return true
    }
}

class TrainingPackRepositoryTest {
    private val embedded = EmbeddedTrainingPacks { t, i -> if (t == "openings" && i == "italian") """{"embedded":true}""" else null }
    private fun repo(s: AssetSource, d: FakeDisk = FakeDisk(), wifiOnly: Boolean = false, onWifi: Boolean = true) =
        TrainingPackRepository(s, d, embedded, { wifiOnly }, { onWifi })

    @Test fun downloadsVerifiesAndCaches() = runTest {
        val src = TrainingSource(manifest(V1, 1), V1); val r = repo(src)
        assertEquals(TrainingPackContent("""{"v":1}""", TrainingOrigin.Downloaded), r.load("openings", "italian"))
        assertEquals(TrainingOrigin.Cached, r.load("openings", "italian")!!.origin)
        assertEquals(1, src.fetches)
    }

    @Test fun downloadUrlIsBasePlusManifestPath() = runTest {
        // same shape tools/training-pack publishes: bucket-root assets.json, `training` entry path = uploaded object key
        val src = TrainingSource(manifest(V1, 1), V1)
        repo(src).load("openings", "italian")
        assertEquals(listOf("https://x.test/v1/training/openings/italian.json"), src.urls)
        assertEquals("https://pub-8c0c94397695464aaca3878ae54a5c04.r2.dev/assets.json", KtorAssetSource.MANIFEST_URL)
    }

    @Test fun noNetworkFallsBackToEmbedded() = runTest {
        assertEquals(TrainingOrigin.Embedded, repo(TrainingSource(null, V1)).load("openings", "italian")!!.origin)
    }

    @Test fun noNetworkUsesPreviouslyCachedPack() = runTest {
        val d = FakeDisk(); val src = TrainingSource(manifest(V1, 1), V1)
        repo(src, d).load("openings", "italian"); src.manifest = null
        assertEquals(TrainingOrigin.Cached, repo(src, d).load("openings", "italian")!!.origin)
    }

    @Test fun wrongShaIsRejectedAndEmbeddedIsUsed() = runTest {
        val d = FakeDisk(); val r = repo(TrainingSource(manifest(V1, 1, sha = "0".repeat(64)), V1), d)
        assertEquals(TrainingOrigin.Embedded, r.load("openings", "italian")!!.origin)
        assertNull(d.done[PATH])
    }

    @Test fun newVersionReplacesTheCachedPack() = runTest {
        val d = FakeDisk(); val src = TrainingSource(manifest(V1, 1), V1)
        repo(src, d).load("openings", "italian")
        src.manifest = manifest(V2, 2); src.body = V2
        val c = repo(src, d).load("openings", "italian")!!
        assertEquals(TrainingOrigin.Downloaded, c.origin); assertEquals("""{"v":2,"x":"novo"}""", c.json)
        assertEquals(2, src.fetches)
    }

    @Test fun failedUpdateKeepsTheOlderCachedPack() = runTest {
        val d = FakeDisk(); val src = TrainingSource(manifest(V1, 1), V1)
        repo(src, d).load("openings", "italian")
        src.manifest = manifest(V2, 2); src.reachable = false
        val c = repo(src, d).load("openings", "italian")!!
        assertEquals(TrainingOrigin.Cached, c.origin); assertEquals("""{"v":1}""", c.json)
    }

    @Test fun wifiOnlyOffWifiSkipsTheDownload() = runTest {
        val src = TrainingSource(manifest(V1, 1), V1)
        assertEquals(TrainingOrigin.Embedded, repo(src, wifiOnly = true, onWifi = false).load("openings", "italian")!!.origin)
        assertEquals(0, src.fetches)
    }

    @Test fun unknownPackWithoutEmbeddedIsNull() = runTest {
        assertNull(repo(TrainingSource(manifest(V1, 1), V1)).load("endgames", "rook"))
    }

    @Test fun manifestWithBadTrainingEntryIsRejected() {
        assertNotNull(AssetManifest.parse(manifest(V1, 1)))
        assertNull(AssetManifest.parse(manifest(V1, 1).replace("openings/italian", "hacks/italian")))
        assertNull(AssetManifest.parse(manifest(V1, 1).replace(PATH, "../x.json")))
        assertTrue(AssetManifest.parse("""{"version":1,"base":"https://x.test/","packs":{}}""")!!.training.isEmpty())
    }
}
