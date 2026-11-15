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
