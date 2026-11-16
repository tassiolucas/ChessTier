package app.chesstier.academy.middlegame

import app.chesstier.chess.ChessGame
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Content QA of the 8 Middlegame positions (#306): each FEN is legal by the rules of chess, the right side is to move, and the
 * mechanical claims of the texts (outpost, open file, space, castling) hold on the board. No engine: everything is checked by rules.
 */
class MiddlegamePositionsTest {
    /** Side to move each lesson is written for. */
    private val sideToMove = mapOf(
        "fund-open-file" to 'w', "fund-outpost" to 'w', "imb-bishop-pair" to 'w', "imb-space" to 'b',
        "struct-iqp" to 'w', "struct-carlsbad" to 'w', "calc-candidates" to 'w', "calc-staged" to 'w',
    )

    private class Board(fen: String) {
        val cells = Array(8) { CharArray(8) { ' ' } } // [rank 0..7 = 1..8][file]
        val parts = fen.split(" ")

        init {
            val rows = parts[0].split("/")
            require(rows.size == 8) { "8 ranks" }
            rows.forEachIndexed { i, row ->
                var f = 0
                for (c in row) if (c.isDigit()) f += c - '0' else { require(f < 8) { "rank too long" }; cells[7 - i][f++] = c }
                require(f == 8) { "rank $row must have 8 files" }
            }
        }

        fun at(sq: String): Char = cells[sq[1] - '1'][sq[0] - 'a']
        fun count(c: Char): Int = cells.sumOf { row -> row.count { it == c } }
        fun squaresOf(c: Char): List<String> =
            (0..7).flatMap { r -> (0..7).filter { cells[r][it] == c }.map { "${'a' + it}${r + 1}" } }
        fun pawnsOnFile(file: Int): Int = (0..7).count { cells[it][file] == 'P' || cells[it][file] == 'p' }
        /** Pawns of the side beyond its own 4th rank (white: ranks 5-7, black: ranks 4-2). */
        fun spacePawns(white: Boolean): Int =
            (0..7).sumOf { r -> (0..7).count { f -> if (white) cells[r][f] == 'P' && r >= 4 else cells[r][f] == 'p' && r <= 3 } }
    }

    @Test
    fun everyFenIsLegalAndTheRightSideMoves() {
        assertEquals(8, MiddlegameCatalog.lessons.size)
        MiddlegameCatalog.lessons.forEach { l ->
            val b = Board(l.fen)
            assertEquals(1, b.count('K'), "${l.id}: one white king"); assertEquals(1, b.count('k'), "${l.id}: one black king")
            val wk = b.squaresOf('K').single(); val bk = b.squaresOf('k').single()
            assertTrue(abs(wk[0] - bk[0]) > 1 || abs(wk[1] - bk[1]) > 1, "${l.id}: kings adjacent")
            listOf(0, 7).forEach { r -> b.cells[r].forEach { assertFalse(it == 'P' || it == 'p', "${l.id}: pawn on back rank") } }
            assertTrue(b.count('P') <= 8 && b.count('p') <= 8, "${l.id}: at most 8 pawns")
            // extra pieces must come from promotions: extras <= missing pawns
            fun extras(up: Boolean): Int {
                val s = if (up) "QRBN" else "qrbn"
                val start = mapOf('q' to 1, 'r' to 2, 'b' to 2, 'n' to 2)
                return s.sumOf { maxOf(0, b.count(it) - start.getValue(it.lowercaseChar())) }
            }
            assertTrue(extras(true) <= 8 - b.count('P'), "${l.id}: too many white pieces"); assertTrue(extras(false) <= 8 - b.count('p'), "${l.id}: too many black pieces")
            assertEquals(sideToMove[l.id].toString(), b.parts[1], "${l.id}: side to move")
            // castling rights need king and rook at home
            val rights = b.parts[2]
            if ('K' in rights) assertTrue(b.at("e1") == 'K' && b.at("h1") == 'R', "${l.id}: K right")
            if ('Q' in rights) assertTrue(b.at("e1") == 'K' && b.at("a1") == 'R', "${l.id}: Q right")
            if ('k' in rights) assertTrue(b.at("e8") == 'k' && b.at("h8") == 'r', "${l.id}: k right")
            if ('q' in rights) assertTrue(b.at("e8") == 'k' && b.at("a8") == 'r', "${l.id}: q right")
            val game = ChessGame.fromFen(l.fen)
            assertEquals(b.parts[0], game.placement, "${l.id}: engine reads the same board")
            assertFalse(game.inCheck(), "${l.id}: side to move not in check")
            assertTrue(game.legalMoves().isNotEmpty(), "${l.id}: has moves")
            val other = ChessGame.fromFen(l.fen.replace(" ${b.parts[1]} ", if (b.parts[1] == "w") " b " else " w "))
            assertFalse(other.inCheck(), "${l.id}: side not to move is in check (illegal)")
        }
    }

    @Test
    fun theRightOptionIsFirstPartOfAnAnswerTheTextsGive() = runBlocking {
        MiddlegameCatalog.lessons.forEach { l ->
            val t = assertNotNull(MiddlegameTexts.of(l.id))
            assertTrue(l.correctOption in t.options.indices, "${l.id}: correct option exists")
            assertTrue(getString(t.options[l.correctOption]).isNotBlank())
        }
    }

    @Test
    fun openFileLessonHasNoPawnsOnTheFileAndTheMoverHasARookThere() {
        val l = MiddlegameCatalog.lessons.first { it.id == "fund-open-file" }
        val b = Board(l.fen)
        assertEquals(0, b.pawnsOnFile(3), "d-file has no pawns")
        assertTrue(b.squaresOf('R').any { it[0] == 'd' }, "white rook on the d-file")
        assertTrue(b.squaresOf('r').none { it[0] == 'd' }, "black has not occupied the file yet")
    }

    @Test
    fun outpostLessonUsesTheRealOutpostSquare() {
        val l = MiddlegameCatalog.lessons.first { it.id == "fund-outpost" }
        val b = Board(l.fen)
        assertEquals("d5", l.outpost)
        assertTrue(b.squaresOf('p').none { it[0] == 'c' || it[0] == 'e' }, "no black pawn on c/e")
        assertEquals('P', b.at("e4"), "e4 pawn supports d5"); assertEquals('N', b.at("c3"), "knight on c3 can go to d5")
        assertEquals(' ', b.at("d5"), "d5 empty")
    }

    @Test
    fun spaceLessonGivesTheMoverLessSpaceThanTheOpponent() = runBlocking {
        val l = MiddlegameCatalog.lessons.first { it.id == "imb-space" }
        val b = Board(l.fen)
        assertEquals("b", b.parts[1])
        assertTrue(b.spacePawns(white = true) > b.spacePawns(white = false), "white has more space (pawns beyond the 4th rank)")
        assertEquals('P', b.at("e5")); assertEquals('P', b.at("d4")); assertEquals('p', b.at("d5")); assertEquals('p', b.at("e6"))
        // material is equal: the lesson is about space, not about a piece up
        val vals = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)
        fun mat(white: Boolean) = vals.entries.sumOf { (k, v) -> v * b.count(if (white) k.uppercaseChar() else k) }
        assertEquals(mat(true), mat(false), "equal material")
        // option 1 attacks the base of the white chain with ...c5: the c-pawn is still at home and c5 is free
        assertEquals('p', b.at("c7")); assertEquals(' ', b.at("c5"))
        val t = assertNotNull(MiddlegameTexts.of(l.id))
        assertEquals(0, l.correctOption)
        assertTrue(getString(t.options[0]).contains("c5"), "right option is ...c5")
    }

    @Test
    fun stagedLessonHasAnOpenCFile() {
        val b = Board(MiddlegameCatalog.lessons.first { it.id == "calc-staged" }.fen)
        assertEquals(0, b.pawnsOnFile(2), "c-file open for both")
        assertEquals(' ', b.at("d2"), "Bd2 is possible")
        assertEquals('B', b.at("c1"))
    }

    @Test
    fun candidatesLessonRightMoveIsTheMateTheTextClaims() {
        val l = MiddlegameCatalog.lessons.first { it.id == "calc-candidates" }
        val g = ChessGame.fromFen(l.fen)
        assertTrue(g.applyMove(assertNotNull(g.parseMove("d1d8"))), "Rd8 is legal")
        assertTrue(g.isCheckmate(), "Rd8 is checkmate, as the explanation says")
    }

    @Test
    fun carlsbadAndIqpPawnsMatchTheIntro() {
        val c = Board(MiddlegameCatalog.lessons.first { it.id == "struct-carlsbad" }.fen)
        listOf("a2", "b2", "d4", "e3").forEach { assertEquals('P', c.at(it), it) }
        listOf("a7", "b7", "c6", "d5").forEach { assertEquals('p', c.at(it), it) }
        assertEquals(0, c.squaresOf('P').count { it[0] == 'c' }, "no white c pawn: c-file open for White")
        val i = Board(MiddlegameCatalog.lessons.first { it.id == "struct-iqp" }.fen)
        assertEquals('P', i.at("d4"))
        assertTrue(i.squaresOf('P').none { it[0] == 'c' || it[0] == 'e' }, "d4 is isolated")
    }

    @Test
    fun textsOnlyTalkAboutCastlingWhenSomeKingHasCastled() = runBlocking {
        MiddlegameCatalog.lessons.forEach { l ->
            val b = Board(l.fen)
            val t = assertNotNull(MiddlegameTexts.of(l.id))
            val text = (listOf(t.intro, t.explanation) + t.options).map { getString(it) }.joinToString(" ")
            if (text.contains("roque")) {
                val castled = b.squaresOf('K').single() in listOf("g1", "c1") || b.squaresOf('k').single() in listOf("g8", "c8")
                assertTrue(castled, "${l.id}: text speaks of castling but no king has castled")
            }
        }
    }

    @Test
    fun squaresNamedInTheIntroHoldThePiecesTheyClaim() = runBlocking {
        // "peão ... em e5" style claims in the intro: every "<pawn word> ... <square>" must name a square with a pawn of some colour
        MiddlegameCatalog.lessons.forEach { l ->
            val b = Board(l.fen)
            val intro = getString(assertNotNull(MiddlegameTexts.of(l.id)).intro)
            Regex("peões? (?:branco |preto )?em ((?:[a-h][1-8](?:, | e )?)+)").findAll(intro).forEach { m ->
                Regex("[a-h][1-8]").findAll(m.groupValues[1]).forEach { sq ->
                    assertTrue(b.at(sq.value).lowercaseChar() == 'p', "${l.id}: intro says pawn on ${sq.value}")
                }
            }
        }
    }
}
