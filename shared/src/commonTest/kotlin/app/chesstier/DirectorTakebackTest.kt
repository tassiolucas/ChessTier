package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.Intent
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Voltar lance devolve ao diretor as janelas de fala do lance desfeito (#202). */
class DirectorTakebackTest {
    private fun insight(ply: Int, concept: Concept) = MoveInsight(
        ply = ply, mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK, isPlayer = true,
        piece = PieceType.KNIGHT, from = "g1", to = "f3", san = "Nf3", quality = MoveQuality.GOOD,
        concepts = listOf(ConceptHit(concept)), missed = emptyList(), refutation = null,
        phase = CoachPhase.MIDDLEGAME,
    )

    private fun director() = CommentaryDirector(CoachVoice(), random = Random(3))

    @Test
    fun replayingTheSamePlyAfterTakebackStillSpeaks() {
        val d = director()
        assertEquals(Intent.EXPLAIN_CONCEPT, d.onMove(insight(1, Concept.ROOK_OPEN_FILE))?.intent, "premissa: o primeiro lance fala")
        d.onTakeback(remainingPlies = 0)
        assertEquals(Intent.EXPLAIN_CONCEPT, d.onMove(insight(1, Concept.KNIGHT_OUTPOST))?.intent)
    }

    @Test
    fun takebackKeepsTheWindowOfMovesThatRemain() {
        val d = director()
        d.onMove(insight(1, Concept.ROOK_OPEN_FILE))
        d.onTakeback(remainingPlies = 2) // o lance 1 não foi desfeito
        assertEquals(null, d.onMove(insight(3, Concept.KNIGHT_OUTPOST))?.takeIf { it.intent == Intent.EXPLAIN_CONCEPT })
    }
}
