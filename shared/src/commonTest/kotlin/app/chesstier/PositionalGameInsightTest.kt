package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A quiet Najdorf-type middlegame (no tactics): white's knight takes the d5 outpost, trades it for the e7 bishop
 * (keeping the bishop pair) and a rook takes the half-open d file. The same moves feed the simulator scenario
 * `estrategia-partida-posicional` (composeApp/desktopTest).
 */
class PositionalGameInsightTest {
    private val opening = "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 f8e7".split(" ")

    /** White move to play, then black's reply (null for the last move). */
    private val plan = listOf("c3d5" to "b8d7", "d5e7" to "d8e7", "d1d2" to "e8g8", "a1d1" to null)

    private fun conceptsPerWhiteMove(): List<Set<Concept>> {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        opening.forEach { game.applyMove(Move.fromUci(it)!!) }
        return plan.map { (white, black) ->
            val concepts = InsightBuilder.build(game.fen(), white).concepts.map { it.concept }.toSet()
            game.applyMove(Move.fromUci(white)!!)
            black?.let { game.applyMove(Move.fromUci(it)!!) }
            concepts
        }
    }

    @Test fun threeQuietMovesEachCarryAPositionalIdea() {
        val perMove = conceptsPerWhiteMove()
        assertTrue(Concept.KNIGHT_OUTPOST in perMove[0], "Nd5: $perMove")
        assertTrue(Concept.BISHOP_PAIR_GAINED in perMove[1], "Nxe7: $perMove")
        assertTrue(Concept.SEMI_OPEN_FILE in perMove[3], "Rd1: $perMove")
    }

    @Test fun theQuietQueenMoveStaysQuietAndNoMoveIsATactic() {
        val perMove = conceptsPerWhiteMove()
        assertTrue(perMove[2].none { it.category == Concept.Category.STRUCTURE }, "Qd2: $perMove")
        assertTrue(perMove.flatten().none { it.category == Concept.Category.TACTIC }, "tactics: $perMove")
    }
}
