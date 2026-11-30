package app.chesstier.badge

import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster

/** Tutors that have a presentation film in their pack (AssetStore). */
val TUTORS_WITH_VIDEO: List<String> = listOf("sarah")

/**
 * One card of Colecionáveis > Vídeos (#532, AC-TAB-07): the tutor's presentation film. [unlocked] films play;
 * the others show a padlock and "Libere vencendo X".
 */
data class VideoEntry(val tutorId: String, val floor: Int, val unlocked: Boolean, val beaten: Boolean = false) {
    /** Text rule of the locked card (#732): a beaten tutor whose film does not exist yet must not say "Libere vencendo". */
    val lockHint: VideoLockHint
        get() = when {
            unlocked -> VideoLockHint.None
            beaten -> VideoLockHint.ComingSoon
            else -> VideoLockHint.BeatTutor
        }
}

enum class VideoLockHint { None, BeatTutor, ComingSoon }

/**
 * The 12 tutors in floor order. A film is released once its tutor was beaten or the player already watched it
 * (Sarah's is seen at the start); a tutor with no film in the pack yet stays locked.
 */
fun tutorVideoEntries(journey: JourneyProgress, seen: Set<String>, withVideo: List<String> = TUTORS_WITH_VIDEO): List<VideoEntry> {
    val beaten = unlockedTutorBoards(journey).toSet()
    return Roster.all.map { VideoEntry(it.id, it.floor, unlocked = it.id in withVideo && (it.id in seen || it.id in beaten), beaten = it.id in beaten) }
}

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
