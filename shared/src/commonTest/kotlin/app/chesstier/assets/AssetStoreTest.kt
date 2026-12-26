package app.chesstier.assets

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val BYTES = "0123456789".encodeToByteArray()
private const val SHA = "84d89877f0d4041efb6bf91a16f0248f2fd573e6af05c19f96bedb9f882f7882"

private fun manifestJson(sha: String = SHA) =
    """{"version":1,"base":"https://x.test/","packs":{"sarah":{"tutor":"sarah","files":[{"path":"v1/sarah/intro.mp4","kind":"video","size":10,"sha256":"$sha"}]}}}"""

class FakeDisk : AssetDisk {
    val parts = mutableMapOf<String, ByteArray>()
    val done = mutableMapOf<String, ByteArray>()
    override fun finalPath(path: String) = if (path in done) "/cache/$path" else null
    override fun read(path: String): ByteArray? = done[path]
    override fun partSize(path: String) = parts[path]?.size?.toLong() ?: 0L
    override fun resetPart(path: String) { parts[path] = ByteArray(0) }
    override fun appendPart(path: String, bytes: ByteArray) { parts[path] = (parts[path] ?: ByteArray(0)) + bytes }
    override fun sha256OfPart(path: String): String = sha256Hex(parts[path] ?: ByteArray(0))
    override fun commit(path: String) { done[path] = parts.remove(path) ?: ByteArray(0) }
    var finalHashes = 0
    override fun sha256OfFinal(path: String): String? { finalHashes++; return done[path]?.let(::sha256Hex) }
    override fun delete(path: String) { done.remove(path) }
    override fun discardPart(path: String) { parts.remove(path) }
    override fun clear() { parts.clear(); done.clear() }
}

class FakeSource(var manifest: String? = manifestJson(), var failAfter: Int? = null, var body: ByteArray = BYTES) : AssetSource {
    val offsets = mutableListOf<Long>()
    override suspend fun manifest(): String? = manifest
    override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean {
        offsets += from
        sink.begin(resumed = from > 0)
        val chunk = body.copyOfRange(from.toInt(), body.size)
        val limit = failAfter
        return if (limit != null && chunk.size > limit) { sink.write(chunk.copyOf(limit)); failAfter = null; false } else { sink.write(chunk); true }
    }
}

class AssetStoreTest {
    private fun store(source: FakeSource, disk: FakeDisk = FakeDisk(), wifiOnly: Boolean = false, onWifi: Boolean = true) =
        PackAssetStore(source, disk, wifiOnly = { wifiOnly }, onWifi = { onWifi })

    @Test fun invalidManifestIsRejected() {
        assertNull(AssetManifest.parse("not json"))
        assertNull(AssetManifest.parse(manifestJson(sha = "abc")))
        assertNull(AssetManifest.parse(manifestJson().replace("v1/sarah/intro.mp4", "../etc/passwd")))
        assertNotNull(AssetManifest.parse(manifestJson()))
    }

    @Test fun wrongSha256IsRejectedAndNothingIsCached() = runTest {
        val s = store(FakeSource(manifest = manifestJson(sha = "0".repeat(64))))
        val r = s.ensurePack("sarah")
        assertTrue(r is PackResult.Failed, "$r")
        assertNull(s.cachedPath("v1/sarah/intro.mp4"))
    }

    @Test fun interruptedDownloadResumesFromWhereItStopped() = runTest {
        val source = FakeSource(failAfter = 4)
        val s = store(source)
        assertTrue(s.ensurePack("sarah") is PackResult.Failed)
        assertEquals(PackResult.Ready, s.ensurePack("sarah"))
        assertEquals(listOf(0L, 4L), source.offsets)
        assertNotNull(s.cachedPath("v1/sarah/intro.mp4"))
    }

    @Test fun noNetworkFailsWithoutThrowingAndTheFlowSkipsTheVideo() = runTest {
        val s = store(FakeSource(manifest = null))
        assertTrue(s.ensurePack("sarah") is PackResult.Failed)
        assertNull(s.fetchIntroVideo("sarah"))
    }

    @Test fun noNetworkAndNoCacheLeavesNoPlayableFilm() = runTest {
        val s = store(FakeSource(manifest = null))
        assertEquals(app.chesstier.lessons.IntroVideoSource.Pending, s.introVideoSourceNow("sarah"))
        assertNull(s.fetchIntroVideo("sarah"))
        assertEquals(app.chesstier.lessons.IntroVideoSource.Pending, s.introVideoSourceNow("sarah"))
    }

    @Test fun wrongShaLeavesNoPlayableFilm() = runTest {
        val s = store(FakeSource(manifest = manifestJson(sha = "0".repeat(64))))
        assertNull(s.fetchIntroVideo("sarah"))
        assertEquals(app.chesstier.lessons.IntroVideoSource.Pending, s.introVideoSourceNow("sarah"))
    }

    @Test fun firstUseDownloadsAndSecondUsesTheCache() = runTest {
        val source = FakeSource()
        val s = store(source)
        val first = s.fetchIntroVideo("sarah")
        assertNotNull(first)
        assertEquals(first, s.fetchIntroVideo("sarah"))
        assertEquals(1, source.offsets.size)
    }

    @Test fun wifiOnlyBlocksDownloadOffWifi() = runTest {
        val source = FakeSource()
        val s = store(source, wifiOnly = true, onWifi = false)
        assertEquals(PackResult.WaitingForWifi, s.ensurePack("sarah"))
        assertTrue(source.offsets.isEmpty())
    }

    @Test fun unknownTutorFails() = runTest {
        assertTrue(store(FakeSource()).ensurePack("nobody") is PackResult.Failed)
    }
}

class IntroVideoStartTest {
    private class StuckSource : AssetSource {
        override suspend fun manifest(): String? = kotlinx.coroutines.awaitCancellation()
        override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean = kotlinx.coroutines.awaitCancellation()
    }

    @Test fun withTheDownloadStuckTheSourceIsPendingAndNothingBlocks() = runTest {
        val s = PackAssetStore(StuckSource(), FakeDisk(), wifiOnly = { false }, onWifi = { true })
        assertEquals(app.chesstier.lessons.IntroVideoSource.Pending, s.introVideoSourceNow("sarah"))
    }

    @Test fun aCachedFilmIsPlayedAsALocalFile() = runTest {
        val disk = FakeDisk().also { it.done["v1/sarah/intro.mp4"] = BYTES }
        val s = PackAssetStore(StuckSource(), disk, wifiOnly = { false }, onWifi = { true })
        assertEquals(app.chesstier.lessons.IntroVideoSource.LocalFile("/cache/v1/sarah/intro.mp4"), s.introVideoSourceNow("sarah"))
    }
}
