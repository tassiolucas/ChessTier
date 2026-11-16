package app.chesstier.academy.middlegame

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress

/** Meio de jogo card: lessons finished out of the catalog. */
class MiddlegameArea(private val progress: MiddlegameProgressStore) : AcademyArea {
    override val id = AcademyAreaId.MIDDLEGAME
    override fun progress() = AcademyProgress(MiddlegameSection.entries.sumOf(progress::doneIn), MiddlegameCatalog.lessons.size)
    override fun accepts(itemId: String) = MiddlegameCatalog.lessons.any { it.id == itemId }
}
