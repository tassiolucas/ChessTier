package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChessRulesTest {
    private fun perft(g: ChessGame, depth: Int): Long {
        if (depth == 0) return 1
        val moves = g.legalMoves()
        if (depth == 1) return moves.size.toLong()
        var n = 0L
        for (m in moves) {
            val c = g.copy()
            c.applyMove(m)
            n += perft(c, depth - 1)
        }
        return n
    }

    // Posições e contagens de referência do Chess Programming Wiki (perft results).
    @Test fun perftStart() = assertEquals(8_902L, perft(ChessGame(), 3))

    @Test fun perftKiwipete() = assertEquals(
        97_862L,
        perft(ChessGame.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 3),
    )

    @Test fun perftPosition3EnPassantAndPins() = assertEquals(
        43_238L,
        perft(ChessGame.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"), 4),
    )

    @Test fun perftPosition4PromotionsAndCastling() = assertEquals(
        9_467L,
        perft(ChessGame.fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"), 3),
    )

    @Test fun perftPosition5() = assertEquals(
        62_379L,
        perft(ChessGame.fromFen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"), 3),
    )

    @Test fun cannotCastleThroughAttackedSquare() {
        val g = ChessGame.fromFen("4k3/8/8/8/2b5/8/8/4K2R w K - 0 1")
        assertFalse(g.legalMoves().any { it == Move("e1", "g1") })
    }

    @Test fun cannotCastleOutOfCheck() {
        val g = ChessGame.fromFen("4k3/8/8/8/8/8/4r3/4K2R w K - 0 1")
        assertFalse(g.legalMoves().any { it == Move("e1", "g1") })
    }

    @Test fun queenSideCastleAllowsAttackedB1() {
        // b1 atacado não impede O-O-O (o rei não passa por b1).
        val g = ChessGame.fromFen("1r2k3/8/8/8/8/8/8/R3K3 w Q - 0 1")
        assertTrue(g.legalMoves().any { it == Move("e1", "c1") })
    }

    @Test fun capturingRookRemovesCastlingRight() {
        val g = ChessGame.fromFen("4k2r/8/8/8/8/8/8/B3K3 w k - 0 1")
        assertTrue(g.applyMove(Move("a1", "h8")))
        assertFalse(g.castling.contains('k'))
    }

    @Test fun illegalMoveDoesNotChangePosition() {
        val g = ChessGame()
        val before = g.fen()
        assertFalse(g.applyMove(Move("e2", "e5")))
        assertEquals(before, g.fen())
    }

    @Test fun promotionRequiresPiece() {
        val g = ChessGame.fromFen("8/4P3/8/8/8/8/8/k6K w - - 0 1")
        assertFalse(g.applyMove(Move("e7", "e8")))
        assertTrue(g.applyMove(Move("e7", "e8", 'Q')))
        assertEquals("4Q3/8/8/8/8/8/8/k6K", g.placement)
    }

    @Test fun underPromotionIsOfferedAppliedAndWrittenInSan() {
        val fen = "7k/4P3/8/8/8/8/8/4K3 w - - 0 1"
        assertEquals(setOf('q', 'r', 'b', 'n'), ChessGame.fromFen(fen).promotionChoices("e7", "e8").toSet())
        assertEquals(emptyList(), ChessGame.fromFen(fen).promotionChoices("e1", "e2"))
        val g = ChessGame.fromFen(fen)
        assertEquals("e8=N", g.san(Move("e7", "e8", 'n')))
        assertEquals("e7e8n", Move("e7", "e8", 'n').uci())
        assertTrue(g.applyMove(Move("e7", "e8", 'n')))
        assertEquals("4N2k/8/8/8/8/8/8/4K3", g.placement)
    }

    @Test fun sanNotation() {
        val g = ChessGame()
        assertEquals("e4", g.san(Move("e2", "e4")))
        assertEquals("Nf3", g.san(Move("g1", "f3")))
        val castle = ChessGame.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        assertEquals("O-O", castle.san(Move("e1", "g1")))
        assertEquals("O-O-O", castle.san(Move("e1", "c1")))
        // Desambiguação: dois cavalos podem ir para d2.
        val knights = ChessGame.fromFen("4k3/8/8/8/8/8/8/1N2KN2 w - - 0 1")
        assertEquals("Nbd2", knights.san(Move("b1", "d2")))
        assertEquals("Nfd2", knights.san(Move("f1", "d2")))
        val promo = ChessGame.fromFen("k7/4P3/8/8/8/8/8/7K w - - 0 1")
        assertEquals("e8=Q+", promo.san(Move("e7", "e8", 'q')))
        val mate = ChessGame.fromFen("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1")
        assertEquals("Ra8#", mate.san(Move("a1", "a8")))
        val capture = ChessGame.fromFen("4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1")
        assertEquals("exd5", capture.san(Move("e4", "d5")))
    }

    @Test fun parseSanAndUci() {
        val g = ChessGame()
        assertEquals(Move("g1", "f3"), g.parseMove("Nf3"))
        assertEquals(Move("e2", "e4"), g.parseMove("e2e4"))
        assertNull(g.parseMove("Nf6"))
        val castle = ChessGame.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        assertEquals(Move("e1", "g1"), castle.parseMove("O-O"))
        assertEquals(Move("e1", "c1"), castle.parseMove("0-0-0"))
    }

    @Test fun enPassant() {
        val g = ChessGame()
        listOf("e2e4", "a7a6", "e4e5", "d7d5").forEach { assertTrue(g.applyMove(Move.fromUci(it)!!)) }
        assertEquals("d6", g.enPassant)
        assertEquals("exd6", g.san(Move("e5", "d6")))
        assertTrue(g.applyMove(Move("e5", "d6")))
        assertNull(g.pieceAt("d5"))
    }

    @Test fun insufficientMaterial() {
        assertTrue(ChessGame.fromFen("8/8/8/4k3/8/8/8/4K3 w - - 0 1").isInsufficientMaterial())
        assertTrue(ChessGame.fromFen("8/8/8/4k3/8/8/8/4KN2 w - - 0 1").isInsufficientMaterial())
        assertTrue(ChessGame.fromFen("8/8/8/4kb2/8/8/8/1B2K3 w - - 0 1").isInsufficientMaterial())
        assertFalse(ChessGame.fromFen("8/8/8/4k3/8/8/8/2B1KB2 w - - 0 1").isInsufficientMaterial())
        assertFalse(ChessGame.fromFen("8/8/8/4k3/8/8/4P3/4K3 w - - 0 1").isInsufficientMaterial())
    }

    @Test fun mateAndStalemate() {
        val mate = ChessGame.fromFen("R5k1/5ppp/8/8/8/8/8/6K1 b - - 0 1")
        assertTrue(mate.isCheckmate())
        val stale = ChessGame.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertTrue(stale.isStalemate())
    }

    @Test fun inferMove() {
        val g = ChessGame()
        val after = g.placementAfter(Move("g1", "f3"))
        assertNotNull(ChessGame.inferMoveFromPlacements(g, after))
        assertEquals(Move("g1", "f3"), ChessGame.inferMoveFromPlacements(g, after))
    }
}
