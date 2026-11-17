package app.chesstier.lessons

import app.chesstier.navigation.Destination
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Where a tap on the tutor's card goes: her video the first time, the lessons afterwards. */
fun tutorCardEntry(tutorId: String, videoSeen: Boolean): Destination.FullScreen =
    if (videoSeen) Destination.TutorLessons else Destination.IntroVideo(tutorId)

/** Tutors whose presentation video was watched (the saved shape of "intro-videos.v1"). */
object SeenIntroVideos {
    private val serializer = SetSerializer(String.serializer())

    /** Boundary: unreadable JSON means nothing was seen yet. */
    fun restore(text: String?): Set<String> = text?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() } ?: emptySet()

    fun encode(seen: Set<String>): String = Json.encodeToString(serializer, seen)
}

/** A request to move the film to [positionMs]; [id] makes two seeks to the same spot distinct for the player. */
data class SeekRequest(val id: Int, val positionMs: Long)

/**
 * What the player shows (#363): the film fills the screen with the controls hidden; a tap on the screen shows or hides
 * them (Pular, the seek bar and pause). [finished] hands over to the next screen.
 */
data class IntroVideoPlayback(
    val paused: Boolean = false,
    val finished: Boolean = false,
    val controlsVisible: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val seek: SeekRequest? = null,
) {
    /** Progress of the film from 0 to 1; 0 while the length is unknown. */
    val fraction: Float get() = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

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

/** Where the film comes from: the app bundle today, a file of the tutor pack (AssetStore, #311) once it exists. */
sealed interface IntroVideoSource {
    data object Bundled : IntroVideoSource
    data class LocalFile(val path: String) : IntroVideoSource
}

fun introVideoSource(localPath: String?, exists: (String) -> Boolean): IntroVideoSource =
    localPath?.takeIf(exists)?.let(IntroVideoSource::LocalFile) ?: IntroVideoSource.Bundled

/** Where the stack goes when the film ends: null means back to the screen below (a replay from the presentation). */
fun afterIntroVideo(replay: Boolean, presentation: Destination.FullScreen?): Destination.FullScreen? =
    if (replay) null else presentation ?: Destination.TutorLessons
