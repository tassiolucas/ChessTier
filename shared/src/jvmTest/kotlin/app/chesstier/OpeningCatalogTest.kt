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
private const val LOAD_RUNS = 3
private const val CALIBRATION_RUNS = 9
private const val MAX_LOAD_TO_BASELINE = 40.0 // observed 4-17 on a runner at load average ~50
/** Fixed allocation, hashing and sorting workload: it scales with the machine speed like the catalog load does. */
private fun calibrationWork() {
    val map = HashMap<String, Int>()
    for (i in 0 until 400_000) map["k${i * 7919 % 200_003}-${i % 31}"] = i
    check(map.keys.sorted().size == map.size)
}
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

    /**
     * Stable regression guard: the load is compared with a baseline measured in the same test (a fixed CPU/allocation
     * workload that does not touch the code under test), so a loaded runner slows both and the ratio holds. Best of several runs of each
     * drops scheduler spikes. Only a real regression (e.g. quadratic indexing) breaks the ratio.
     */
    @Test
    fun loadTimeIsMeasuredAndBounded() {
        val text = assetFile.readText()
        fun bestMs(runs: Int, block: () -> Unit): Double =
            (1..runs).minOf { val t = System.nanoTime(); block(); (System.nanoTime() - t) / 1e6 }
        calibrationWork() // warm-up (JIT)
        val baseline = bestMs(CALIBRATION_RUNS, ::calibrationWork)
        val load = bestMs(LOAD_RUNS) { OpeningIndex(OpeningCatalog.parse(text)) }
        val ratio = load / maxOf(baseline, 1.0)
        println("opening book load: $load ms, baseline: $baseline ms, ratio: $ratio")
        assertTrue(ratio < MAX_LOAD_TO_BASELINE, "carga lenta: $load ms contra linha de base $baseline ms (razão $ratio)")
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
