package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertTrue

/** QA flood probe: replays common opening lines and bounds how often the new strategy concepts fire. */
class StrategyDetectorsFloodTest {
    private val games = mapOf(
        "ruy-lopez-chigorin" to "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8 h2h3 c6a5 b3c2 c7c5 d2d4 d8c7 b1d2 c5d4 c3d4 a5c6 d2b3",
        "sicilian-najdorf" to "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 c8e6 f2f3 b8d7 d1d2 f8e7 e1c1 e8g8 g2g4 b7b5 g4g5 b5b4 c3e2 f6e8",
        "qgd-exchange" to "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3 b8d7 a1c1 c7c6 f1d3 d5c4 d3c4 f6d5 g5e7 d8e7 c3d5 e6d5 c4d3 f8e8",
    )
    private val tracked = setOf(
        Concept.KNIGHT_OUTPOST, Concept.SEMI_OPEN_FILE, Concept.BISHOP_PAIR_GAINED, Concept.ROOK_ON_SEVENTH,
        Concept.PASSED_PAWN_CREATED, Concept.ISOLATES_ENEMY_PAWN, Concept.KING_SHIELD_BROKEN, Concept.HOLE_NEAR_KING,
    )

    @Test fun newConceptsDoNotFloodRealOpeningLines() {
        var plies = 0
        var hits = 0
        for ((name, line) in games) {
            val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
            for (uci in line.split(" ")) {
                val concepts = InsightBuilder.build(game.fen(), uci).concepts.map { it.concept }.filter { it in tracked }
                if (concepts.isNotEmpty()) println("FLOOD-PROBE $name $uci -> $concepts")
                plies++
                hits += concepts.size
                game.applyMove(Move.fromUci(uci)!!)
            }
        }
        println("FLOOD-PROBE total plies=$plies hits=$hits")
        assertTrue(hits <= plies / 8, "novos conceitos disparam demais: $hits em $plies lances")
    }
}
