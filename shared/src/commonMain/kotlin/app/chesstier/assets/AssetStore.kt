package app.chesstier.assets

import app.chesstier.lessons.IntroVideoSource
import app.chesstier.platform.logInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.StateFlow

/** Result of making a tutor pack available offline. */
sealed interface PackResult {
    data object Ready : PackResult
    /** "Wi-Fi only" is on and the device is not on Wi-Fi. */
    data object WaitingForWifi : PackResult
    data class Failed(val reason: String) : PackResult
}

/** Heavy tutor assets (video, voices) downloaded on demand into a disk cache. */
interface AssetStore {
    /** 0f..1f of the pack being downloaded; 0f when idle. */
    val progress: StateFlow<Float>

    /** Local path of a verified cached file, or null. Never touches the network. */
    fun cachedPath(path: String): String?

    /** Public https URL of a file of the manifest, for streaming; null when unknown or offline. Never waits for a running download. */
    suspend fun remoteUrl(path: String): String? = null

    /** Downloads (or resumes) every file of the tutor's pack. Never throws; cancel by cancelling the coroutine. */
    suspend fun ensurePack(tutorId: String): PackResult

    suspend fun clear()
}

/** Local path of the tutor's intro video: the cache if present, else the pack is fetched; null means "skip the video". */
suspend fun AssetStore.fetchIntroVideo(tutorId: String, file: String = "intro.mp4"): String? {
    val path = "v1/$tutorId/$file"
    cachedPath(path)?.let { return it }
    return if (ensurePack(tutorId) == PackResult.Ready) cachedPath(path) else null
}

/** What to play right now: the cached pack file if there is one, else [IntroVideoSource.Pending]. Never waits for the network. */
fun AssetStore.introVideoSourceNow(tutorId: String, file: String = "intro.mp4"): IntroVideoSource =
    cachedPath("v1/$tutorId/$file")?.let(IntroVideoSource::LocalFile) ?: IntroVideoSource.Pending

/**
 * Gets the intro film ready and reports where to play it from via [onSource] (AC-VID-09). Returns false when the film
 * cannot be played at all (offline, wrong checksum): the caller shows the error state with "Pular".
 *
 * Cached file: plays from it. Otherwise the film is streamed from its R2 url right away (the file is faststart and the
 * host answers Range) while the pack downloads and is verified in the background to fill the cache; the film in play is
 * never swapped. Without a stream url it waits for the download, as before. Logs ChessTier/Video with the time of each stage.
 */
suspend fun AssetStore.prepareIntroVideo(tutorId: String, file: String = "intro.mp4", onSource: (IntroVideoSource) -> Unit): Boolean = coroutineScope {
    val path = "v1/$tutorId/$file"
    val t0 = TimeSource.Monotonic.markNow()
    fun log(stage: String) = logInfo("intro-video $tutorId: $stage em ${t0.elapsedNow().inWholeMilliseconds} ms", VIDEO_TAG)
    cachedPath(path)?.let { log("arquivo em cache"); onSource(IntroVideoSource.LocalFile(it)); return@coroutineScope true }
    val pack = async { ensurePack(tutorId).also { log("pacote baixado e verificado ($it)") } }
    val url = remoteUrl(path)
    if (url != null) {
        log("streaming liberado")
        onSource(IntroVideoSource.Remote(url))
        pack.await() // keeps filling the cache; the caller's scope outlives the screen
        return@coroutineScope true
    }
    if (pack.await() != PackResult.Ready) return@coroutineScope false
    val local = cachedPath(path) ?: return@coroutineScope false
    onSource(IntroVideoSource.LocalFile(local))
    true
}

private const val VIDEO_TAG = "ChessTier/Video"
