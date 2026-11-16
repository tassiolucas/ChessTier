package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PromotionChoicesQaTest {
    private val all = setOf('q', 'r', 'b', 'n')

    @Test fun capturePromotionOffersFourPieces() {
        val g = ChessGame.fromFen("6r1/5P2/8/8/8/8/8/k6K w - - 0 1")
        assertEquals(all, g.promotionChoices("f7", "g8").toSet())
        assertEquals(all, g.promotionChoices("f7", "f8").toSet())
    }

    @Test fun blackPromotionOffersFourPieces() {
        val g = ChessGame.fromFen("7k/8/8/8/8/8/p7/4K3 b - - 0 1")
        assertEquals(all, g.promotionChoices("a2", "a1").toSet())
        g.applyMove(Move("a2", "a1", 'n'))
        assertTrue(g.fen().startsWith("7k/8/8/8/8/8/8/n3K3"))
    }

    @Test fun nonPromotionMovesHaveNoChoices() {
        val g = ChessGame.fromFen("6r1/5P2/8/8/8/8/8/k6K w - - 0 1")
        assertTrue(g.promotionChoices("h1", "h2").isEmpty())
        assertTrue(ChessGame().promotionChoices("e2", "e4").isEmpty())
        assertTrue(g.promotionChoices("f7", "e8").isEmpty())
    }
}
