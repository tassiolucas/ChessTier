package app.chesstier.academy.tactics

import app.chesstier.academy.AcademyArea
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyProgress

/** Táticas card: themes with at least one puzzle solved clean, out of the catalog themes. Resume items: `theme:<key>` or `cycle`. */
class TacticsArea(private val store: TacticsStore) : AcademyArea {
    override val id = AcademyAreaId.TACTICS
    override fun progress() = store.load().themeProgress().let { AcademyProgress(it.started, it.total) }
    override fun accepts(itemId: String) = itemId == "cycle" || (itemId.startsWith("theme:") && TacticsCatalog.byKey(itemId.removePrefix("theme:")) != null)
}
