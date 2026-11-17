package app.chesstier.academy.openings

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val root = File("../composeApp/src/commonMain/composeResources/files")
private val catalogText by lazy { File(root, "openings/openings.tsv").readText() }
private val catalog by lazy { OpeningCatalog.parse(catalogText) }
private val index by lazy { OpeningIndex(catalog) }
private val realBook by lazy { assertNotNull(FichaBookReader.parse(File(root, "academy/openings/fichas.json").readText())) }

private fun ficha(
    id: String = "x", eco: String = "C50", pgn: String = "e4 e5 Nf3 Nc6 Bc4",
    why: String = "Desenvolvimento rápido e pressão sobre f7, o ponto mais frágil das pretas.",
    traps: List<FichaLine> = listOf(FichaLine("Armadilha", "e4 e5 Nf3 Nc6 Bc4 Nd4", "Ideia da armadilha em uma frase.")),
    noTraps: String? = null, white: List<String> = listOf("Ocupar o centro com c3 e d4."),
    black: List<String> = listOf("Desenvolver e trocar no centro."), levelMin: Int = 1, levelMax: Int = 2,
    variations: List<FichaLine> = emptyList(),
) = Ficha(id, eco, "Italiana", FichaSide.WHITE, levelMin, levelMax, pgn, why, white, black,
    "Centro aberto depois de c3 e d4.", variations, traps, noTraps)

private fun check(vararg f: Ficha, minimum: Boolean = false): List<String> =
    FichaCheck.problems(FichaBook(f.toList()), catalog, index).filter { !minimum || !it.contains("fichas") }

class FichaBookTest {
    @Test fun aCompleteFichaHasNoProblems() = assertEquals(emptyList(), check(ficha(), minimum = true))

    @Test fun illegalMoveInMainLineIsReported() {
        val p = check(ficha(pgn = "e4 e5 Nf3 Nc6 Bc4 Bc5 Qh8"), minimum = true)
        assertTrue(p.any { it.contains("illegal move") && it.contains("Qh8") }, "got $p")
    }

    @Test fun illegalMoveInVariationAndTrapIsReported() {
        val bad = FichaLine("v", "e4 e5 Ke3", "ideia")
        assertTrue(check(ficha(variations = listOf(bad)), minimum = true).any { it.contains("illegal move") })
        assertTrue(check(ficha(traps = listOf(bad)), minimum = true).any { it.contains("illegal move") })
    }

    @Test fun checkAndMateMarksMustBeTrue() {
        val fakeMate = FichaLine("v", "e4 e5 Nf3 Nc6 Bc4 Bc5 Bxf7#", "ideia da linha com mate falso")
        assertTrue(check(ficha(variations = listOf(fakeMate)), minimum = true).any { it.contains("mark") && it.contains("Bxf7#") })
        val real = FichaLine("v", "e4 e5 Nf3 Nc6 Bc4 Bc5 Bxf7+", "ideia da linha com xeque verdadeiro")
        assertEquals(emptyList(), check(ficha(variations = listOf(real)), minimum = true))
    }

    @Test fun duplicateIdAndDuplicateEcoNameAreReported() {
        val p = check(ficha(id = "a"), ficha(id = "a"), minimum = true)
        assertTrue(p.any { it.contains("duplicate id") }, "got $p")
        assertTrue(p.any { it.contains("duplicate eco+name") }, "got $p")
    }

    @Test fun ecoMustExistAndLineMustBeInTheBook() {
        assertTrue(check(ficha(eco = "Z99"), minimum = true).any { it.contains("eco") })
        assertTrue(check(ficha(pgn = "a3 a6 b3 b6 c3 c6 d3"), minimum = true).any { it.contains("not in the opening book") })
    }

    @Test fun missingWhyPlansOrLevelAreReported() {
        assertTrue(check(ficha(why = "curto"), minimum = true).any { it.contains("why") })
        assertTrue(check(ficha(white = emptyList()), minimum = true).any { it.contains("whitePlans") })
        assertTrue(check(ficha(black = listOf(" ")), minimum = true).any { it.contains("blackPlans") })
        assertTrue(check(ficha(levelMin = 3, levelMax = 2), minimum = true).any { it.contains("level") })
        assertTrue(check(ficha(levelMin = 0), minimum = true).any { it.contains("level") })
    }

    @Test fun noTrapsRequiresAnExplanation() {
        assertTrue(check(ficha(traps = emptyList()), minimum = true).any { it.contains("traps") })
        assertEquals(emptyList(), check(ficha(traps = emptyList(), noTraps = "Linha sólida sem armadilha clássica."), minimum = true))
    }

    @Test fun englishPieceLettersInUserTextAreReported() {
        assertTrue(check(ficha(why = "Desenvolver com Nf3 e atacar o centro rapidamente com o bispo."), minimum = true)
            .any { it.contains("English notation") })
    }

    @Test fun portugueseNotationReplacesPieceLettersOnly() {
        assertEquals("1.e4 e5 2.Cf3 Cc6 3.Bc4 Bc5", PortugueseNotation.fromSan("1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5"))
        assertEquals("Dxd5 Txe1+ Rg1 Bxb5 exd5 O-O=D", PortugueseNotation.fromSan("Qxd5 Rxe1+ Kg1 Bxb5 exd5 O-O=Q"))
        assertEquals("b8=D+ a1=C", PortugueseNotation.fromSan("b8=Q+ a1=N"))
    }

    @Test fun readerRejectsBrokenJsonWithoutThrowing() {
        assertEquals(null, FichaBookReader.parse("{ não é json"))
        assertEquals(null, FichaBookReader.parse("""{"fichas":[{"id":"x"}]}"""))
    }

    // ----- the real content -----
    @Test fun realBookHasAtLeast45FichasAndNoProblems() {
        assertTrue(realBook.fichas.size >= 45, "only ${realBook.fichas.size} fichas")
        assertEquals(emptyList(), FichaCheck.problems(realBook, catalog, index))
    }

    @Test fun realBookCoversEveryEcoFamilyAndEveryLevel() {
        assertEquals(setOf('A', 'B', 'C', 'D', 'E'), realBook.fichas.map { it.eco.first() }.toSet())
        assertEquals(setOf(1, 2, 3, 4), realBook.fichas.flatMap { it.levelMin..it.levelMax }.toSet())
    }

    @Test fun realBookDescribesTheFiveEcoFamiliesAndEveryFichaBelongsToOne() {
        assertEquals(listOf("A", "B", "C", "D", "E"), realBook.families.map { it.eco })
        assertTrue(realBook.families.all { it.name.isNotBlank() && it.summary.length >= 20 })
        assertTrue(realBook.fichas.all { f -> realBook.families.any { it.eco == f.eco.take(1) } })
    }

    @Test fun catalogFamilyRootIsTheNameBeforeTheFirstColon() {
        assertEquals("Sicilian Defense", CatalogFamily.root("Sicilian Defense: Najdorf Variation, English Attack"))
        assertEquals("Italian Game", CatalogFamily.root("Italian Game"))
        assertTrue(catalog.entries.all { CatalogFamily.root(it.englishName).isNotBlank() })
    }

    @Test fun catalogHasNoRepeatedEcoNameLine() {
        val entries = catalog.entries
        assertEquals(entries.size, entries.map { Triple(it.eco, it.englishName, it.movesUci) }.toSet().size)
    }
}

class FichaTrainableTest {
    @Test fun everyRealFichaCanBeTrainedFromEitherSide() {
        realBook.fichas.forEach { f ->
            assertNotNull(LineTrainer.of(f, FichaSide.WHITE), "${f.id} white")
            assertNotNull(LineTrainer.of(f, FichaSide.BLACK), "${f.id} black")
        }
    }
}

class RealFichaBandsTest {
    @Test fun everyRealFichaCoversAtLeastOneTutorBand() {
        for (f in realBook.fichas) {
            val span = app.chesstier.academy.TutorBands.eloSpan(f.levelMin..f.levelMax)
            assertTrue(span.min < span.max, f.id)
            assertTrue(app.chesstier.academy.TutorBands.floorsOfLevels(f.levelMin..f.levelMax).count() > 0, f.id)
        }
    }

    @Test fun theRecommendedFilterOfEachBandFindsRealFichas() {
        for (band in app.chesstier.academy.TutorBands.all) {
            val hits = OpeningBrowser.grouped(realBook, "", SideFilter.ALL, band.floor).sumOf { it.fichas.size }
            assertTrue(hits > 0, "no ficha for floor ${band.floor} (${band.minElo}-${band.maxElo})")
        }
    }
}
