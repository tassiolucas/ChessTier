package app.chesstier.lessons

import app.chesstier.navigation.Destination
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Where a tap on the tutor's card goes: her video the first time, the lessons afterwards. */
fun tutorCardEntry(tutorId: String, videoSeen: Boolean): Destination.FullScreen =
    if (videoSeen) Destination.TutorLessons else Destination.IntroVideo(tutorId)

/** Só a Sarah tem o filme de apresentação (#844): o banner dos outros tutores não oferece "Rever apresentação". */
fun hasIntroFilm(tutorId: String): Boolean = tutorId == TutorLessons.SARAH.tutorId

/** Tutors whose presentation video was watched (the saved shape of "intro-videos.v1"). */
object SeenIntroVideos {
    private val serializer = SetSerializer(String.serializer())

    /** Boundary: unreadable JSON means nothing was seen yet. */
    fun restore(text: String?): Set<String> = text?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() } ?: emptySet()

    fun encode(seen: Set<String>): String = Json.encodeToString(serializer, seen)
}

/** Where the film is: getting ready (file or first frame pending), on screen, or unplayable. */
enum class VideoPhase { Preparing, Playing, Failed }

/** A request to move the film to [positionMs]; [id] makes two seeks to the same spot distinct for the player. */
data class SeekRequest(val id: Int, val positionMs: Long)

/**
 * What the player shows (#363): the film fills the screen with the controls hidden; a tap on the screen shows or hides
 * them (Pular, the seek bar and pause). [finished] hands over to the next screen.
 */
data class IntroVideoPlayback(
    val phase: VideoPhase = VideoPhase.Preparing,
    val downloadFraction: Float = 0f,
    val paused: Boolean = false,
    val finished: Boolean = false,
    val controlsVisible: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val seek: SeekRequest? = null,
    /** The player is waiting for data (stall or seek) after the first frame (#959). */
    val rebuffering: Boolean = false,
) {
    /** Progress of the film from 0 to 1; 0 while the length is unknown. */
    val fraction: Float get() = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

    /** Until the first frame is on screen the viewer sees a loading state, never a bare black screen (#476). */
    val showsLoading: Boolean get() = !finished && phase == VideoPhase.Preparing

    val showsError: Boolean get() = !finished && phase == VideoPhase.Failed

    /** After the first frame, a stalled film shows a spinner instead of freezing on the last frame (#959, AC-VID-10). */
    val showsRebuffering: Boolean get() = !finished && !paused && phase == VideoPhase.Playing && rebuffering

    fun buffering(waiting: Boolean): IntroVideoPlayback = if (finished) this else copy(rebuffering = waiting)

    /** "Pular" is always there while the film is not playing, so a stuck or failed film never traps the viewer. */
    val skipVisible: Boolean get() = showsLoading || showsError || controlsVisible

    fun downloading(fraction: Float): IntroVideoPlayback = copy(downloadFraction = fraction.coerceIn(0f, 1f))

    fun firstFrameShown(): IntroVideoPlayback = if (phase == VideoPhase.Preparing) copy(phase = VideoPhase.Playing) else this

    fun failed(): IntroVideoPlayback = if (finished) this else copy(phase = VideoPhase.Failed)

    fun tap(): IntroVideoPlayback = if (finished) this else copy(controlsVisible = !controlsVisible)

    fun togglePause(): IntroVideoPlayback = if (finished) this else copy(paused = !paused, controlsVisible = true)

    /** Idle timeout: a paused film keeps its controls, since the viewer is still deciding. */
    fun hideControls(): IntroVideoPlayback = if (paused) this else copy(controlsVisible = false)

    fun progress(positionMs: Long, durationMs: Long): IntroVideoPlayback = copy(positionMs = positionMs, durationMs = durationMs)

    fun seekTo(fraction: Float): IntroVideoPlayback {
        if (finished || durationMs <= 0) return this
        val target = (fraction.coerceIn(0f, 1f) * durationMs).toLong()
        return copy(positionMs = target, seek = SeekRequest((seek?.id ?: 0) + 1, target))
    }

    fun finish(): IntroVideoPlayback = IntroVideoPlayback(finished = true)
}

/** The video follows the voice setting: muted voice means a silent film. */
fun introVideoVolume(voiceMuted: Boolean): Float = if (voiceMuted) 0f else 1f

/** Where the film comes from: nowhere yet (the R2 pack is still downloading) or a verified file of the tutor pack (AssetStore). */
sealed interface IntroVideoSource {
    data object Pending : IntroVideoSource
    data class LocalFile(val path: String) : IntroVideoSource
    /** The film streamed from the R2 pack (https, Range): it starts before the pack finishes downloading (AC-VID-09). */
    data class Remote(val url: String) : IntroVideoSource
}

/** Where the stack goes when the film ends: null means back to the screen below (a replay from the presentation). */
fun afterIntroVideo(replay: Boolean, presentation: Destination.FullScreen?): Destination.FullScreen? =
    if (replay) null else presentation ?: Destination.TutorLessons

/**
 * Player buffer thresholds for the short presentation film (#959): ExoPlayer's default waits 2,5 s of media before
 * the first frame (about 8 s of download at ~50 KB/s for this 1,28 Mbps film); half a second is enough for a clip
 * that is faststart (moov first) and served with Range.
 */
object IntroVideoBuffer {
    const val START_MS = 500
    const val REBUFFER_MS = 1_500
    const val MIN_BUFFER_MS = 5_000
    const val MAX_BUFFER_MS = 15_000

    /** Time to download [START_MS] of a film of [filmKBps] over a link of [linkKBps]. */
    fun firstFrameWaitMs(filmKBps: Int, linkKBps: Int): Long = START_MS.toLong() * filmKBps / linkKBps
}
