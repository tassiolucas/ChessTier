package app.chesstier.academy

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

    fun home(rating: Int, store: AcademyStore): AcademyHomeState {
        val level = TutorBands.forElo(rating)
        val cards = AcademyAreaId.entries.map { id ->
            val area = byId[id]
            AcademyCard(id, area?.progress() ?: AcademyProgress(0, 0), level, available = area != null)
        }
        // Only resume into an area that can still be opened.
        val resume = store.resume()?.takeIf { saved -> AcademyAreaId.fromKey(saved.areaKey)?.let { it in byId } == true }
        return AcademyHomeState(cards, resume)
    }
}
