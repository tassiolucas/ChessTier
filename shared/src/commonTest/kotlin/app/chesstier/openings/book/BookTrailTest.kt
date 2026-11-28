package app.chesstier.openings.book

import app.chesstier.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun san(moves: String) = moves.split(' ').filter { it.isNotEmpty() }

/** UCI moves for the SAN [moves] played from the start. */
private fun uci(moves: String): List<String> {
    val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
    return san(moves).map { token ->
        val move = assertNotNull(game.parseMove(token), token)
        assertTrue(game.applyMove(move), token)
        move.uci()
    }
}

class BookTrailTest {
    private val tree = OpeningBookTree.build(
        listOf(
            BookLine(LineKind.CATALOG, "C44", "Scotch Game", san("e4 e5 Nf3 Nc6 d4")),
            BookLine(LineKind.MAIN, "C50", "Italiana", san("e4 e5 Nf3 Nc6 Bc4 Bc5"), "italiana"),
            BookLine(LineKind.VARIATION, "C50", "Dois Cavalos", san("e4 e5 Nf3 Nc6 Bc4 Nf6"), "italiana"),
            BookLine(LineKind.CATALOG, "C50", "Italian Game: Hungarian", san("e4 e5 Nf3 Nc6 Bc4 Be7")),
            BookLine(LineKind.CATALOG, "C51", "Evans Gambit", san("e4 e5 Nf3 Nc6 Bc4 Bc5 b4")),
            BookLine(LineKind.CATALOG, "C54", "Giuoco Piano: Castling", san("e4 e5 Nf3 Nc6 Bc4 Bc5 O-O Nf6 d3")),
        ),
    ).tree

    private fun trail(moves: String) = BookTrail.of(tree, "italiana", uci(moves))

    @Test
    fun noMovesShowNothing() = assertEquals(BookTrail.EMPTY, BookTrail.of(tree, "italiana", emptyList()))

    @Test
    fun mainLineIsNamedAsSuchWithoutRemark() {
        val t = trail("e4 e5 Nf3 Nc6 Bc4 Bc5")
        assertEquals("Italiana", t.current?.name)
        assertEquals(LineKind.MAIN, t.current?.kind)
        assertNull(t.note)
    }

    @Test
    fun leavingTheStudiedLineNamesTheVariantPlayed() {
        val t = trail("e4 e5 Nf3 Nc6 Bc4 Be7")
        assertEquals(BookNote.LeftStudiedLine(t.current!!.name), t.note)
    }

    @Test
    fun leavingTheBookSaysSo() {
        val t = trail("e4 e5 Nf3 Nc6 Bc4 Bc5 c3")
        assertEquals(BookNote.OutOfBook, t.note)
        assertEquals("Italiana", t.current?.name) // the last thing recognised stays on the strip
    }

    @Test
    fun withoutAStudiedLineNothingIsLeft() {
        val t = BookTrail.of(tree, null, uci("e4 e5 Nf3 Nc6 d4"))
        assertEquals("Abertura Escocesa", t.current?.name)
        assertNull(t.note)
    }

    @Test
    fun transposedOrderRecognisesTheSameLine() {
        val a = trail("e4 e5 Nf3 Nc6 Bc4 Bc5")
        val b = trail("Nf3 Nc6 e4 e5 Bc4 Bc5")
        assertEquals(a.current?.name, b.current?.name)
    }

    @Test
    fun followingTheBookPastTheEndOfTheFichaIsNotLeavingIt() {
        val t = trail("e4 e5 Nf3 Nc6 Bc4 Bc5 b4")
        assertEquals("Gambito Evans", t.current?.name)
        assertNull(t.note)
    }

    @Test
    fun returningToTheBookByTransposition_dropsTheOutOfBookNote() {
        val out = trail("e4 e5 Nf3 Nc6 Bc4 Bc5 d3 Nf6")
        assertEquals(BookNote.OutOfBook, out.note)
        val back = trail("e4 e5 Nf3 Nc6 Bc4 Bc5 d3 Nf6 O-O") // same position as O-O Nf6 d3
        assertNotNull(back.current)
        assertNull(back.note)
    }
}
