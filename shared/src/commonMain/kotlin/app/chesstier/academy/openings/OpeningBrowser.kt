package app.chesstier.academy.openings

import app.chesstier.academy.TutorBands

enum class SideFilter { ALL, WHITE, BLACK }

/** One ECO family with the fichas that survive the current filters. */
data class FamilyGroup(val family: FichaFamily, val fichas: List<Ficha>)

/** Search and filters of the openings list (board 6c). Pure: the screen only shows what this returns. */
object OpeningBrowser {
    private const val ACCENTED = "áàâãäéèêëíìîïóòôõöúùûüç"
    private const val PLAIN = "aaaaaeeeeiiiiooooouuuuc"

    fun filter(fichas: List<Ficha>, query: String = "", side: SideFilter = SideFilter.ALL, floor: Int? = null): List<Ficha> {
        val q = fold(query.trim())
        return fichas.filter { f ->
            (q.isEmpty() || fold(f.name).contains(q) || fold(f.eco).contains(q)) &&
                when (side) {
                    SideFilter.ALL -> true
                    SideFilter.WHITE -> f.side == FichaSide.WHITE
                    SideFilter.BLACK -> f.side == FichaSide.BLACK
                } &&
                (floor == null || floor in TutorBands.floorsOfLevels(f.levelMin..f.levelMax))
        }
    }

    /** Families in book order, each with its matches sorted by ECO; families with no match are left out. */
    fun grouped(book: FichaBook, query: String = "", side: SideFilter = SideFilter.ALL, floor: Int? = null): List<FamilyGroup> {
        val hits = filter(book.fichas, query, side, floor)
        return book.families.mapNotNull { fam ->
            val inFamily = hits.filter { it.eco.startsWith(fam.eco) }.sortedBy { it.eco }
            inFamily.takeIf { it.isNotEmpty() }?.let { FamilyGroup(fam, it) }
        }
    }

    private fun fold(text: String): String =
        text.lowercase().map { c -> ACCENTED.indexOf(c).let { if (it >= 0) PLAIN[it] else c } }.joinToString("")
}
