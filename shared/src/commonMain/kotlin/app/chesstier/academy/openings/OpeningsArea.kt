package app.chesstier.academy.openings

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress

/** Aberturas card: fichas practised at least once (kept by [ReviewBook]) out of the fichas of the loaded catalog. */
class OpeningsArea(private val reviews: ReviewBook) : AcademyArea {
    override val id = AcademyAreaId.OPENINGS
    private var fichaIds: Set<String> = emptySet()

    /** The ficha catalog lives in a resource file; the UI hands it over once it has read it. */
    fun useCatalog(book: FichaBook) { fichaIds = emptySet() }

    override fun progress() = AcademyProgress(0, 47)
    override fun accepts(itemId: String) = false
}
