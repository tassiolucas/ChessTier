package app.chesstier

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.analysis.OpeningNames
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val assetFile = File("../composeApp/src/commonMain/composeResources/files/openings/openings.tsv")
private fun String.uci(): List<String> = split(' ')

class OpeningCatalogTest {
    private val catalog by lazy { OpeningCatalog.parse(assetFile.readText()) }
    private val index by lazy { OpeningIndex(catalog) }

    @Test
    fun parseKeepsGoodLinesAndCountsBadOnes() {
        val tsv = "# comentário\n\nC50\tItalian Game\t1. e4 e5 2. Nf3 Nc6 3. Bc4\nX00\tLixo\t1. e4 e5 2. Qh8\nsó-uma-coluna\n"
        val parsed = OpeningCatalog.parse(tsv)
        assertEquals(1, parsed.entries.size)
        assertEquals("e2e4 e7e5 g1f3 b8c6 f1c4".uci(), parsed.entries.single().movesUci)
        assertEquals(2, parsed.rejected)
    }

    @Test
    fun realAssetIsSmallAndAlmostFullyValid() {
        assertTrue(assetFile.length() <= 1_000_000, "asset > 1 MB")
        assertTrue(catalog.entries.size > 3000, "só ${catalog.entries.size} aberturas")
        assertEquals(0, catalog.rejected)
    }

    @Test
    fun loadTimeIsMeasuredAndBounded() {
        val start = System.nanoTime()
        OpeningIndex(OpeningCatalog.parse(assetFile.readText()))
        val ms = (System.nanoTime() - start) / 1_000_000
        println("opening book load: $ms ms")
        assertTrue(ms < 10_000, "carga lenta: $ms ms")
    }

    @Test
    fun italianAndNajdorfHaveTheirPortugueseNames() {
        assertEquals("Abertura Italiana", index.name("e2e4 e7e5 g1f3 b8c6 f1c4".uci()))
        val najdorf = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6".uci()
        assertEquals("Defesa Siciliana, Variante Najdorf", index.name(najdorf))
    }

    @Test
    fun transpositionIsRecognisedWithTheNewBook() {
        val viaTransposition = "g1f3 c7c5 e2e4 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6".uci()
        assertEquals("Defesa Siciliana, Variante Najdorf", index.name(viaTransposition))
        assertTrue(index.isBook(viaTransposition))
        assertFalse(index.isBook("h2h3 h7h6 h3h4 h6h5 a2a3 a7a6 a3a4".uci()))
    }

    @Test
    fun translatesStructuralTerms() {
        assertEquals("Defesa Siciliana, Variante Najdorf", OpeningNames.translate("Sicilian Defense: Najdorf Variation"))
        assertEquals("Gambito da Dama Aceito", OpeningNames.translate("Queen's Gambit Accepted"))
        assertEquals("Defesa Índia do Rei", OpeningNames.translate("King's Indian Defense"))
    }

    @Test
    fun atLeast95PercentOfTheTop500AreFullyTranslatedAndNeverEmpty() {
        // Sem estatística de uso no dado, "top-500" = as 500 linhas mais curtas (as mais jogadas em qualquer nível).
        val top = catalog.entries.sortedBy { it.movesUci.size }.take(500)
        val leftovers = top.filter { e ->
            val pt = OpeningNames.translate(e.englishName)
            assertTrue(pt.isNotBlank(), e.englishName)
            pt.split(Regex("[ ,:-]+")).any { it in ENGLISH_STRUCTURAL }
        }
        val pct = 100.0 * (top.size - leftovers.size) / top.size
        assertTrue(pct >= 95.0, "só %.1f%% traduzidos; caem no inglês: %s".format(pct, leftovers.take(15).map { it.englishName }))
    }

    private companion object {
        val ENGLISH_STRUCTURAL = setOf(
            "Variation", "Defense", "Defence", "Gambit", "Opening", "Attack", "Game", "System", "Line", "Declined",
            "Accepted", "Countergambit", "Counterattack", "Pawn", "Knight", "Knights", "Bishop", "Queen's", "King's", "Classical",
            "Modern", "Exchange", "Closed", "Open", "Main", "Four", "Two", "Three", "Sicilian", "Indian", "English", "French",
            "Italian", "Spanish", "Dutch", "Fianchetto", "Reversed", "Accelerated", "Advance", "Formation", "with", "Deferred",
        )
    }
}

class OpeningBookInstallTest {
    @Test
    fun installedCatalogDrivesTheFacadeNames() {
        val before = app.chesstier.analysis.OpeningBook.name("e2e4 e7e5 g1f3 b8c6 f1c4".split(' '))
        assertEquals("Italiana", before)
        app.chesstier.analysis.OpeningBook.install(OpeningIndex(OpeningCatalog.parse(assetFile.readText())))
        try {
            assertEquals("Abertura Italiana", app.chesstier.analysis.OpeningBook.name("e2e4 e7e5 g1f3 b8c6 f1c4".split(' ')))
        } finally {
            app.chesstier.analysis.OpeningBook.uninstall()
        }
    }
}
