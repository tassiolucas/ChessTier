package app.chesstier.assets

import app.chesstier.lessons.IntroVideoSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val URL = "https://x.test/v1/sarah/intro.mp4"
private const val DOWNLOAD_MS = 60_000L // a slow phone: the whole pack takes a minute

/** A store whose pack download is slow but whose URL is known at once (like the R2 with Range). */
private class SlowPackStore(private val streamable: Boolean = true, private val downloadOk: Boolean = true) : AssetStore {
    var cached: String? = null
    var downloads = 0
    override val progress: StateFlow<Float> = MutableStateFlow(0f)
    override fun cachedPath(path: String) = cached
    override suspend fun remoteUrl(path: String) = if (streamable) URL else null
    override suspend fun ensurePack(tutorId: String): PackResult {
        downloads++
        delay(DOWNLOAD_MS)
        if (!downloadOk) return PackResult.Failed("offline")
        cached = "/cache/v1/sarah/intro.mp4"
        return PackResult.Ready
    }
    override suspend fun clear() = Unit
}

class IntroVideoStreamingTest {
    /** AC-VID-09: the film starts within seconds, without waiting for the whole pack to download and be verified. */
    @Test fun ac_vid_09_filmStartsStreamingWithoutWaitingForTheDownload() = runTest {
        val store = SlowPackStore()
        val sources = mutableListOf<Pair<Long, IntroVideoSource>>()
        val job = launch { store.prepareIntroVideo("sarah") { sources += currentTime to it } }
        delay(5_000)
        assertEquals(1, sources.size, "no source after 5 s: the film waits for the download")
        assertEquals(IntroVideoSource.Remote(URL), sources.single().second)
        assertTrue(sources.single().first < 5_000)
        job.join()
    }

    /** AC-VID-09: streaming also fills the cache, so the next time the film plays from the local file. */
    @Test fun ac_vid_09_theDownloadContinuesInTheBackgroundAndFeedsTheCache() = runTest {
        val store = SlowPackStore()
        val sources = mutableListOf<IntroVideoSource>()
        assertTrue(store.prepareIntroVideo("sarah") { sources += it })
        assertEquals(listOf<IntroVideoSource>(IntroVideoSource.Remote(URL)), sources, "the film in play is never swapped mid-way")
        assertEquals("/cache/v1/sarah/intro.mp4", store.cached)
    }

    @Test fun ac_vid_09_aCachedFilmPlaysFromTheFileAndDoesNotDownloadAgain() = runTest {
        val store = SlowPackStore().apply { cached = "/cache/v1/sarah/intro.mp4" }
        val sources = mutableListOf<IntroVideoSource>()
        assertTrue(store.prepareIntroVideo("sarah") { sources += it })
        assertEquals(listOf<IntroVideoSource>(IntroVideoSource.LocalFile("/cache/v1/sarah/intro.mp4")), sources)
        assertEquals(0, store.downloads)
    }

    @Test fun ac_vid_09_withoutAStreamUrlItFallsBackToTheDownloadedFile() = runTest {
        val store = SlowPackStore(streamable = false)
        val sources = mutableListOf<IntroVideoSource>()
        assertTrue(store.prepareIntroVideo("sarah") { sources += it })
        assertEquals(listOf<IntroVideoSource>(IntroVideoSource.LocalFile("/cache/v1/sarah/intro.mp4")), sources)
    }

    @Test fun ac_vid_09_offlineWithoutAStreamUrlSkipsTheFilm() = runTest {
        val store = SlowPackStore(streamable = false, downloadOk = false)
        assertEquals(false, store.prepareIntroVideo("sarah") { error("no source expected") })
    }
}
