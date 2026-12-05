package app.chesstier.lab

import app.chesstier.Golden
import app.chesstier.analysis.Eval
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.coach.CoachPersonas
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Laboratório do comentarista (#585, spec #561 seção 9, I13). A ferramenta é de desenvolvimento e não tem critério AC no livro
 * de aceite; os testes travam o essencial: PGN vira lances, cada meio-lance aparece no relatório, cada fala do diretor sai
 * com texto e motivo, e as metas da seção 3.6 vão no fim.
 */
class CommentaryLabTest {
    private val coachDir = File("../composeApp/src/commonMain/composeResources/files/coach")
    private val game = Golden.game("L97oJWw4")
    private val goldenSpeech = File("src/jvmTest/resources/golden/falas.txt").readLines().filter { it.startsWith("L97oJWw4 ") }

    @BeforeTest
    fun installTheFullBook() = OpeningBook.install(OpeningIndex(OpeningCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/openings/openings.tsv").readText())))

    @AfterTest
    fun uninstallTheFullBook() = OpeningBook.uninstall()

    @Test
    fun aPgnWithHeadersCommentsAndVariationsBecomesTheSameMoves() {
        val san = CommentaryLab.sanOf(game.moves)
        val pgn = buildString {
            appendLine("""[Event "teste"]""")
            appendLine("""[Result "1-0"]""")
            appendLine()
            san.forEachIndexed { i, s -> append(if (i % 2 == 0) "${i / 2 + 1}. " else "").append(s).append(if (i == 2) " {comentário} (3. d4 d5) " else " ") }
            append("1-0")
        }
        assertEquals(game.moves, CommentaryLab.uciMoves(pgn))
    }

    @Test
    fun anIllegalMoveFailsNamingTheMoveNumber() {
        val e = assertFailsWith<IllegalStateException> { CommentaryLab.uciMoves("1. e4 e5 2. Ke4") }
        assertTrue("lance 3 (Ke4)" in e.message!!, e.message)
    }

    @Test
    fun everyPlyAppearsAndEverySpokenOneHasTextEventAndReason() = runTest { // spec #561 I13: momento, fala e motivo
        val r = CommentaryLab.report(game, Golden.recordedEngine(), CoachPersonas.Sarah, coachDir)
        assertEquals(game.moves.size, r.rows.size, "uma linha por meio-lance")
        val spoken = r.rows.filter { it.spoken != null }
        assertEquals(goldenSpeech.size, spoken.size, "as falas são as do ouro (falas.txt)")
        for (row in spoken) {
            assertTrue(!row.text.isNullOrBlank(), "lance ${row.ply} sem texto")
            assertTrue("[[" !in row.text!!, "marca de termo no texto: ${row.text}")
            assertNotNull(row.spoken!!.spec.event ?: row.spoken.spec.intent)
        }
        assertNull(r.rows.first { it.spoken == null }.text, "silêncio não tem fala")
        val opening = r.rows.first { it.spoken != null }
        assertEquals("NAME_OPENING", opening.spoken!!.spec.intent.name)
        assertEquals("BOOK_OPENING", CommentaryLab.reason(opening.spoken.spec).substringBefore(" ·"))
    }

    @Test
    fun theReportListsAllPliesOfEachTutorAndEndsWithTheSection36Goals() = runTest {
        val sarah = CommentaryLab.format(CommentaryLab.report(game, Golden.recordedEngine(), CoachPersonas.Sarah, coachDir))
        val phael = CommentaryLab.format(CommentaryLab.report(game, Golden.recordedEngine(), CoachPersonas.Phael, coachDir))
        for (out in listOf(sarah, phael)) {
            assertEquals(game.moves.size, out.lines().count { Regex("""^\d+\.(\.\.)?\S+ \| (eu|ele) \|""").containsMatchIn(it) })
            assertTrue("metas da seção 3.6" in out && "L97oJWw4:" in out)
        }
        assertTrue("## Sarah" in sarah && "## Phael" in phael)
        assertTrue(sarah.lines().filter { " | NAME_OPENING | " in it }.any { it.contains("P6") }, "evento e intenção na linha")
    }

    @Test
    fun theEngineLinesAreReadFromWhitePointOfView() {
        val (k, line, depth) = UciAnalysisEngine.parseInfo("info depth 18 seldepth 25 multipv 2 score cp 35 nodes 1 pv e7e5 g1f3 b8c6", whiteToMove = false)!!
        assertEquals(2, k); assertEquals(18, depth)
        assertEquals(Eval(cp = -35), line.eval)
        assertEquals(listOf("e7e5", "g1f3", "b8c6"), line.pvUci)
        assertEquals(Eval(mate = 3), UciAnalysisEngine.parseInfo("info depth 9 multipv 1 score mate 3 pv d1h5", true)!!.second.eval)
        assertEquals(Eval(mate = 2), UciAnalysisEngine.parseInfo("info depth 9 multipv 1 score mate -2 pv d1h5", false)!!.second.eval)
        assertNull(UciAnalysisEngine.parseInfo("info string NNUE enabled", true))
    }
}
