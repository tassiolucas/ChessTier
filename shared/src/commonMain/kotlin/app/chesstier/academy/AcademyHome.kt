package app.chesstier.academy

/** One card of the main screen (6b). */
data class AcademyCard(
    val id: AcademyAreaId,
    val progress: AcademyProgress,
    val recommended: AcademyLevel,
    /** False while no area implementation is registered: the card opens "Em breve". */
    val available: Boolean,
)

/** What the main screen shows: the four cards and, if any, where the player stopped. */
data class AcademyHomeState(val cards: List<AcademyCard>, val resume: AcademyResume?)

/** Registered areas; every id without one is still coming soon. */
class AcademyCatalog(areas: List<AcademyArea> = emptyList()) {
    private val byId = areas.associateBy { it.id }

    fun home(rating: Int, store: AcademyStore): AcademyHomeState = AcademyHomeState(emptyList(), null)
}
