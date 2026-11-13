package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A king-and-pawn ending against a wandering king: the pawn runs while the enemy king is outside the square, the
 * king walks in front of it and takes the opposition. The same ideas feed the simulator scenario
 * `final-rei-e-peao` (composeApp/desktopTest), which reaches a king-and-pawn ending from a real game.
 */
class KingPawnGameInsightTest {
    private val startFen = "k7/8/8/8/8/4K3/6P1/8 w - - 0 40"

    /** White move, then black's reply (null for the last move). */
    private val plan = listOf("g2g4" to "a8b7", "e3f4" to "b7c6", "f4f5" to "c6d6", "f5f6" to null)

    private fun conceptsPerWhiteMove(): List<Set<Concept>> {
        val game = ChessGame.fromFen(startFen)
        return plan.map { (white, black) ->
            val concepts = InsightBuilder.build(game.fen(), white).concepts.map { it.concept }.toSet()
            game.applyMove(Move.fromUci(white)!!)
            black?.let { game.applyMove(Move.fromUci(it)!!) }
            concepts
        }
    }

    @Test fun eachIdeaIsCommentedOnTheMoveThatCreatesIt() {
        val perMove = conceptsPerWhiteMove()
        assertTrue(Concept.SQUARE_RULE in perMove[0], "g4: $perMove")
        assertTrue(Concept.KING_IN_FRONT_OF_PAWN in perMove[2], "Kf5: $perMove")
        assertTrue(Concept.OPPOSITION in perMove[3], "Kf6: $perMove")
    }

    @Test fun theQuietKingMoveAndTheLaterMovesDoNotRepeatTheIdeas() {
        val perMove = conceptsPerWhiteMove()
        assertTrue(Concept.KING_IN_FRONT_OF_PAWN !in perMove[3], "Kf6 keeps the king in front: $perMove")
        assertTrue(perMove[1].none { it in setOf(Concept.SQUARE_RULE, Concept.OPPOSITION, Concept.KING_IN_FRONT_OF_PAWN) }, "Kf4: $perMove")
    }
}
