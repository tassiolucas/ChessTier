package app.chesstier.academy.openings

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress

/** Aberturas card: fichas practised at least once (kept by [ReviewBook]) out of [TOTAL] fichas in fichas.json. */
class OpeningsArea(private val reviews: ReviewBook) : AcademyArea {
    override val id = AcademyAreaId.OPENINGS
    override fun progress() = AcademyProgress(reviews.all().size.coerceAtMost(TOTAL), TOTAL)

    companion object { const val TOTAL = 47 }
}
