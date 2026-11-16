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

/** What the player shows: pause toggled by a tap on the screen; [finished] hands over to the next screen. */
data class IntroVideoPlayback(val paused: Boolean = false, val finished: Boolean = false) {
    fun tap(): IntroVideoPlayback = if (finished) this else copy(paused = !paused)
    fun finish(): IntroVideoPlayback = IntroVideoPlayback(paused = false, finished = true)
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
