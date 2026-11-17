package app.chesstier.badge

import app.chesstier.journey.JourneyProgress

/** One film of the video gallery: watched ones can be replayed, the others stay hidden. */
data class VideoEntry(val tutorId: String, val seen: Boolean)

/** Tutors that have a presentation film in their pack (AssetStore). */
val TUTORS_WITH_VIDEO: List<String> = listOf("sarah")

/** The gallery of films, marked from the saved "intro-videos.v1" set. */
fun videoGallery(seen: Set<String>, tutors: List<String> = TUTORS_WITH_VIDEO): List<VideoEntry> =
    tutors.map { VideoEntry(it, it in seen) }

/** Opponent ids whose floor was won: their board is unlocked for the player. */
fun unlockedTutorBoards(journey: JourneyProgress): List<String> =
    collectibles(journey).filter { it.earned }.map { it.opponentId }
