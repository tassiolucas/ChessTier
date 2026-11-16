package app.chesstier.academy.tactics

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress

/** Táticas card. Solved puzzles are not tied to a theme, so the card shows the theme count with no theme done yet. */
class TacticsArea(private val store: TacticsStore) : AcademyArea {
    override val id = AcademyAreaId.TACTICS
    override fun progress() = AcademyProgress(0, TacticsCatalog.themes.size)
    override fun accepts(itemId: String) = false
}
