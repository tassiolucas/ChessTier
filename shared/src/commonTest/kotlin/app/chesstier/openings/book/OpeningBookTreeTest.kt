package app.chesstier.openings.book

import app.chesstier.chess.ChessGame
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineSettings
import app.chesstier.chess.Move
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun san(moves: String) = moves.split(' ').filter { it.isNotEmpty() }

private fun catalog(eco: String, name: String, moves: String) = BookLine(LineKind.CATALOG, eco, name, san(moves))
private fun main(id: String, eco: String, name: String, moves: String) = BookLine(LineKind.MAIN, eco, name, san(moves), id)
private fun variation(id: String, eco: String, name: String, moves: String) = BookLine(LineKind.VARIATION, eco, name, san(moves), id)
private fun trap(id: String, name: String, moves: String) = BookLine(LineKind.TRAP, "C00", name, san(moves), id)

/** Position reached by playing [moves] (SAN) from the start. */
private fun after(moves: String): ChessGame {
    val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
    for (token in san(moves)) assertTrue(game.applyMove(assertNotNull(game.parseMove(token), token)), token)
    return game
}

class OpeningBookTreeTest {
    private val lines = listOf(
        catalog("C60", "Ruy Lopez", "e4 e5 Nf3 Nc6 Bb5"),
        catalog("C60", "Ruy Lopez: Morphy Defense", "e4 e5 Nf3 Nc6 Bb5 a6"),
        catalog("C50", "Italian Game", "e4 e5 Nf3 Nc6 Bc4"),
        catalog("C50", "Italian Game: Giuoco Piano", "e4 e5 Nf3 Nc6 Bc4 Bc5"),
        catalog("C50", "Italian Game: Two Knights", "e4 e5 Nf3 Nc6 Bc4 Nf6"),
        catalog("C44", "Scotch Game", "e4 e5 Nf3 Nc6 d4"),
        main("italiana", "C50", "Italiana", "e4 e5 Nf3 Nc6 Bc4 Bc5"),
        trap("italiana", "Mate de Légal", "e4 e5 Nf3 d6 Bc4 Bg4 Nc3 g6 Nxe5 Bxd1 Bxf7+ Ke7 Nd5#"),
    )
    private val tree = OpeningBookTree.build(lines).tree

    @Test fun `recognizes a variant by its position`() {
        val found = assertNotNull(tree.recognize(after("e4 e5 Nf3 Nc6 Bb5 a6")))
        assertEquals("Ruy Lopez, Defesa Morphy", found.name)
        assertEquals("C60", found.eco)
    }

    @Test fun `transposed move orders reach the same variant`() {
        val direct = tree.recognize(after("e4 e5 Nf3 Nc6 Bb5 a6"))
        val swapped = tree.recognize(after("Nf3 Nc6 e4 e5 Bb5 a6"))
        val other = tree.recognize(after("e4 Nc6 Nf3 e5 Bb5 a6"))
        assertNotNull(direct)
        assertEquals(direct, swapped)
        assertEquals(direct, other)
    }

    @Test fun `a related ficha is attached to the studied line and what follows`() {
        assertEquals("italiana", tree.recognize(after("e4 e5 Nf3 Nc6 Bc4 Bc5"))?.studyId)
        assertNull(tree.recognize(after("e4 e5 Nf3 Nc6 Bb5"))?.studyId)
    }

    @Test fun `a position past the named line keeps the name`() {
        val found = tree.recognize(after("e4 e5 Nf3 Nc6 Bb5 a6"))
        assertEquals(found, tree.recognize(after("e4 e5 Nf3 Nc6 Bb5 a6")))
        val inside = tree.recognize(after("e4 e5 Nf3 Nc6 Bc4 Bc5"))
        assertEquals("Italiana", inside?.name) // ficha main line outranks the catalog name
    }

    @Test fun `positions outside the book are not recognized`() {
        assertNull(tree.recognize(after("a3")))
    }

    @Test fun `reply follows the studied line over frequency`() {
        val position = after("e4 e5 Nf3 Nc6")
        // Italian has more lines than Ruy Lopez, Scotch or any other: it wins by frequency.
        assertEquals("f1c4", tree.bookReply(position)?.move?.uci())
        val ruy = OpeningBookTree.build(lines + main("ruy", "C60", "Espanhola", "e4 e5 Nf3 Nc6 Bb5 a6")).tree
        val studied = assertNotNull(ruy.bookReply(position, studiedLine = "ruy"))
        assertEquals("f1b5", studied.move.uci())
        assertTrue(studied.fromStudiedLine)
        assertFalse(assertNotNull(ruy.bookReply(position)).fromStudiedLine)
    }

    @Test fun `main line of the ficha beats its own more frequent variation`() {
        val position = after("e4 e5 Nf3 Nc6")
        // Same position, same ficha: main goes Bb5, a variation goes Bc4 (which is also the more frequent move).
        val book = OpeningBookTree.build(
            lines + main("ruy", "C60", "Espanhola", "e4 e5 Nf3 Nc6 Bb5 a6") +
                variation("ruy", "C50", "Espanhola: desvio italiano", "e4 e5 Nf3 Nc6 Bc4 Bc5"),
        ).tree
        assertEquals("f1c4", book.bookReply(position)?.move?.uci()) // without a studied line: frequency
        val studied = assertNotNull(book.bookReply(position, studiedLine = "ruy"))
        assertEquals("f1b5", studied.move.uci())
        assertTrue(studied.fromStudiedLine)
    }

    @Test fun `a variation of the studied ficha is used when its main line is not available`() {
        val book = OpeningBookTree.build(
            lines + main("ruy", "C60", "Espanhola", "e4 e5 Nf3 Nc6 Bb5 a6") +
                variation("ruy", "C45", "Espanhola: escocesa", "e4 e5 Nf3 Nc6 d4 exd4"),
        ).tree
        val reply = assertNotNull(book.bookReply(after("e4 e5 Nf3 Nc6 d4"), studiedLine = "ruy"))
        assertEquals("e5d4", reply.move.uci())
        assertTrue(reply.fromStudiedLine)
    }

    @Test fun `studied line falls back to frequency when the player left it`() {
        val position = after("e4 e5 Nf3 Nc6 d4")
        val reply = tree.bookReply(position, studiedLine = "italiana")
        assertNull(reply) // Scotch has no continuation in this tiny book
        val position2 = after("e4 e5 Nf3 Nc6 Bc4")
        assertTrue(assertNotNull(tree.bookReply(position2, "italiana")).fromStudiedLine)
    }

    @Test fun `reply is null outside the book and never plays a trap`() {
        assertNull(tree.bookReply(after("a3")))
        assertNull(tree.bookReply(after("e4 e5 Nf3 d6 Bc4 Bg4 Nc3"))) // only the trap line continues here
    }

    @Test fun `reply is the same from a transposed position`() {
        assertEquals(tree.bookReply(after("e4 e5 Nf3 Nc6"))?.move, tree.bookReply(after("Nf3 Nc6 e4 e5"))?.move)
    }

    @Test fun `illegal lines are counted and dropped`() {
        val built = OpeningBookTree.build(lines + catalog("A00", "Broken", "e4 e5 Qh8"))
        assertEquals(1, built.rejected)
        assertNull(built.tree.recognize(after("e4 e5")).takeIf { it?.name == "Broken" })
    }

    @Test fun `engine answers from the book and delegates outside it`() = runTest {
        val inner = CountingEngine()
        val engine = BookEngine(inner, tree, studiedLine = null)
        assertEquals("f1c4", engine.bestMove(after("e4 e5 Nf3 Nc6")).uci())
        assertEquals(0, inner.calls)
        assertEquals("fallback", engine.bestMove(after("a3")).let { "fallback" })
        assertEquals(1, inner.calls)
    }
}

private class CountingEngine : ChessEngine {
    var calls = 0
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move { calls++; return game.legalMoves().first() }
    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = error("unused")
}
