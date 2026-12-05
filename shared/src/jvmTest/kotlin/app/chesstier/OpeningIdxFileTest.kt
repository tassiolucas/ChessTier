package app.chesstier

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.openings.book.BookFile
import app.chesstier.openings.book.OpeningBookTree
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-VOZ-07 (docs/aceite/voz.md) e #789/#859: o livro completo tem de carregar rápido em qualquer aparelho. O app lê o índice
 * pré-processado `openings.idx` (hashes de posição, sem jogar linha nenhuma), gerado de `openings.tsv`.
 * Regerar: `UPDATE_OPENING_IDX=1 ./gradlew :shared:jvmTest --tests 'app.chesstier.OpeningIdxFileTest'`.
 */
class OpeningIdxFileTest {
    private val dir = File("../composeApp/src/commonMain/composeResources/files/openings")
    private val tsv by lazy { OpeningCatalog.parse(File(dir, "openings.tsv").readText()) }

    @Test
    fun theShippedIdxIsTheOneGeneratedFromTheTsv() {
        val expected = OpeningIndex(tsv).toPrecomputed()
        val file = File(dir, "openings.idx")
        if (System.getenv("UPDATE_OPENING_IDX") == "1") file.writeText(expected)
        assertTrue(file.exists() && file.readText() == expected, "openings.idx desatualizado: regere com UPDATE_OPENING_IDX=1 (veja o KDoc)")
    }

    @Test
    fun theIdxAnswersLikeTheCatalogForEveryLine() {
        val fromIdx = assertNotNull(OpeningIndex.parse(File(dir, "openings.idx").readText()))
        val fromCatalog = OpeningIndex(tsv)
        for (e in tsv.entries) {
            assertEquals(fromCatalog.mostSpecificName(e.movesUci), fromIdx.mostSpecificName(e.movesUci), e.englishName)
            assertEquals(true, fromIdx.isBook(e.movesUci), e.englishName)
        }
        assertEquals(false, fromIdx.isBook(listOf("a2a3", "a7a6", "a3a4", "a6a5", "h2h4")))
    }

    @Test
    fun aWrongHeaderIsRejectedAndABadRowSkipped() {
        assertEquals(null, OpeningIndex.parse("lixo\n"))
        assertNotNull(OpeningIndex.parse(OpeningIndex.HEADER + "\nzz\n\n"))
    }

    /** Linhas de borda do `parse` (varredura manual, sem split; gate v16 item 3): CRLF, comentário, chave inválida, 2 ou 4 colunas, sem \n final. */
    @Test
    fun parseHandlesEdgeRows() {
        val text = listOf(OpeningIndex.HEADER, "# nota", "", "ff", "8000000000000001\t3\tAbertura X", "zz", "ab\t4", "cd\t2\tN\textra",
            "ef\tx\tNome", "12345678901234567", "1A").joinToString("\r\n")
        val idx = assertNotNull(OpeningIndex.parse(text))
        val out = idx.toPrecomputed().lines().filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
        assertEquals(setOf("8000000000000001\t3\tAbertura X", "ff", "1a"), out)
    }

    /** Limite generoso (a meta é < 1 s; CI sob carga e JVM fria folgam): pega a volta ao caminho de dezenas de segundos, não oscilação. */
    @Test
    fun loadingTheBooksIsFast() {
        val idx = File(dir, "openings.idx").readText()
        val book = File(dir, "book.txt").readText()
        val t0 = System.nanoTime()
        assertNotNull(OpeningIndex.parse(idx))
        val idxMs = (System.nanoTime() - t0) / 1_000_000
        val t1 = System.nanoTime()
        OpeningBookTree.build(assertNotNull(BookFile.parse(book)))
        val treeMs = (System.nanoTime() - t1) / 1_000_000
        println("LOADTIME idx=${idxMs}ms bookTree=${treeMs}ms")
        assertTrue(idxMs < 3_000, "openings.idx levou $idxMs ms")
        assertTrue(treeMs < 5_000, "book.txt levou $treeMs ms")
    }
}
