package app.chesstier.badge

import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster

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

/** One of the 12 tutor boards of Colecionáveis > Tabuleiros: locked until the tutor is beaten (#495). */
data class TutorBoardEntry(val opponentId: String, val floor: Int, val unlocked: Boolean, val inUse: Boolean, val hasPalette: Boolean)

/** The 12 tutor boards in floor order; [selectedTutorId] is the one dressing the player's games (only if unlocked). */
fun tutorBoardEntries(journey: JourneyProgress, selectedTutorId: String?): List<TutorBoardEntry> {
    val unlocked = unlockedTutorBoards(journey).toSet()
    return Roster.all.map {
        val open = it.id in unlocked
        TutorBoardEntry(it.id, it.floor, open, inUse = open && it.id == selectedTutorId, hasPalette = OpponentBoards.hasOwnPalette(it))
    }
}
