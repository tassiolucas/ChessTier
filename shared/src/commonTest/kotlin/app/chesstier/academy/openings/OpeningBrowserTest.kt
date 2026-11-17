package app.chesstier.academy.openings

import kotlin.test.Test
import kotlin.test.assertEquals

private fun f(id: String, eco: String, name: String, side: FichaSide, lo: Int, hi: Int) =
    Ficha(id, eco, name, side, lo, hi, "e4 e5", "why", listOf("p"), listOf("p"), "s")

private val book = FichaBook(
    fichas = listOf(
        f("ruy", "C60", "Abertura Espanhola (Ruy López)", FichaSide.WHITE, 2, 4),
        f("ita", "C50", "Abertura Italiana", FichaSide.WHITE, 1, 3),
        f("sic", "B20", "Defesa Siciliana", FichaSide.BLACK, 3, 3),
        f("fra", "C00", "Defesa Francesa", FichaSide.BLACK, 2, 4),
    ),
    families = listOf(
        FichaFamily("A", "Flanco", "x"), FichaFamily("B", "Semiabertas", "x"), FichaFamily("C", "Abertas", "x"),
    ),
)

class OpeningBrowserTest {
    private fun ids(list: List<Ficha>) = list.map { it.id }

    @Test fun noFilterKeepsEverything() = assertEquals(listOf("ruy", "ita", "sic", "fra"), ids(OpeningBrowser.filter(book.fichas)))

    @Test fun searchIgnoresAccentsAndCase() {
        assertEquals(listOf("ruy"), ids(OpeningBrowser.filter(book.fichas, query = "lopez")))
        assertEquals(listOf("ita"), ids(OpeningBrowser.filter(book.fichas, query = "ITALIANA")))
    }

    @Test fun searchAlsoMatchesTheEcoCode() = assertEquals(listOf("sic"), ids(OpeningBrowser.filter(book.fichas, query = "b20")))

    @Test fun sideFilterKeepsOnlyThatSide() {
        assertEquals(listOf("ruy", "ita"), ids(OpeningBrowser.filter(book.fichas, side = SideFilter.WHITE)))
        assertEquals(listOf("sic", "fra"), ids(OpeningBrowser.filter(book.fichas, side = SideFilter.BLACK)))
    }

    @Test fun floorFilterKeepsFichasWhoseTutorBandsCoverTheFloor() {
        assertEquals(listOf("ita"), ids(OpeningBrowser.filter(book.fichas, floor = 1))) // N1..N3 = floors 1..8
        assertEquals(listOf("ruy", "ita", "fra"), ids(OpeningBrowser.filter(book.fichas, floor = 5)))
        assertEquals(listOf("ruy", "fra"), ids(OpeningBrowser.filter(book.fichas, floor = 10)))
    }

    @Test fun filtersCombine() = assertEquals(listOf("fra"), ids(OpeningBrowser.filter(book.fichas, "fran", SideFilter.BLACK, 5)))

    @Test fun groupsFollowFamilyOrderAndSortByEco() {
        val g = OpeningBrowser.grouped(book)
        assertEquals(listOf("B", "C"), g.map { it.family.eco }) // A has no fichas, so it is omitted
        assertEquals(listOf("fra", "ita", "ruy"), ids(g[1].fichas))
    }

    @Test fun groupsDropFamiliesLeftEmptyByTheFilters() =
        assertEquals(listOf("B"), OpeningBrowser.grouped(book, query = "sic", side = SideFilter.BLACK, floor = 7).map { it.family.eco })
}
