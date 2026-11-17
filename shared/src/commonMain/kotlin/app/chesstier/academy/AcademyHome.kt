package app.chesstier.academy

import app.chesstier.journey.EloRules
import app.chesstier.journey.JourneyProgress

/** One card of the main screen (6b). */
data class AcademyCard(
    val id: AcademyAreaId,
    val progress: AcademyProgress,
    /** Tutor band of the player's current Elo (#367, #412). */
    val recommended: TutorBand,
    /** False while no area implementation is registered: the card opens "Em breve". */
    val available: Boolean,
)

/** What the main screen shows: the four cards and, if any, where the player stopped. */
data class AcademyHomeState(val cards: List<AcademyCard>, val resume: AcademyResume?)

/** Registered areas; every id without one is still coming soon. */
class AcademyCatalog(areas: List<AcademyArea> = emptyList()) {
    private val byId = areas.associateBy { it.id }

    /**
     * [rating] is the stored Elo; it is clamped to the current tutor's band (#367) so a new player (floor 1)
     * gets Sarah's band, never above the floor they can reach.
     */
    fun home(rating: Int, store: AcademyStore, journey: JourneyProgress = JourneyProgress()): AcademyHomeState {
        val elo = EloRules.clamp(rating, journey)
        val level = TutorBands.all[minOf(TutorBands.forElo(elo).floor, journey.currentFloor) - 1]
        val cards = AcademyAreaId.entries.map { id ->
            val area = byId[id]
            AcademyCard(id, area?.progress() ?: AcademyProgress(0, 0), level, available = area != null)
        }
        // Only resume into an area that can still be opened.
        val resume = store.resume()?.takeIf { saved -> AcademyAreaId.fromKey(saved.areaKey)?.let { it in byId } == true }
        return AcademyHomeState(cards, resume)
    }
}
