package app.chesstier.academy.openings

enum class SideFilter { ALL, WHITE, BLACK }

/** One ECO family with the fichas that survive the current filters. */
data class FamilyGroup(val family: FichaFamily, val fichas: List<Ficha>)

/** Search and filters of the openings list (board 6c). Pure: the screen only shows what this returns. */
object OpeningBrowser {
    fun filter(fichas: List<Ficha>, query: String = "", side: SideFilter = SideFilter.ALL, level: Int? = null): List<Ficha> = fichas

    fun grouped(book: FichaBook, query: String = "", side: SideFilter = SideFilter.ALL, level: Int? = null): List<FamilyGroup> = emptyList()
}
