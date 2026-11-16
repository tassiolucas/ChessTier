package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CoachDirector
import app.chesstier.coach.director.Intent
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Voltar lance devolve ao diretor as janelas de fala do lance desfeito (#202). */
class DirectorTakebackTest {
    private val improves = MoveExplanation.ImprovesPiece(PieceType.KNIGHT, "f3", Concept.DEVELOPS_MINOR)
    private val defends = MoveExplanation.Defends(PieceType.BISHOP, PieceType.PAWN, "e4")

    private fun insight(ply: Int, why: MoveExplanation) = MoveInsight(
        ply = ply, mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK, isPlayer = true,
        piece = PieceType.KNIGHT, from = "g1", to = "f3", san = "Nf3", quality = MoveQuality.GOOD,
        concepts = listOf(ConceptHit(Concept.CONTROLS_CENTER)), missed = emptyList(), refutation = null,
        phase = CoachPhase.OPENING, explanations = listOf(why),
    )

    private fun director() = CoachDirector(CoachVoice(), random = Random(3))

    @Test
    fun replayingTheSamePlyAfterTakebackStillSpeaksTheReason() {
        val d = director()
        assertEquals(Intent.EXPLAIN_WHY, d.onMove(insight(1, improves))?.intent, "premissa: o primeiro lance explica")
        d.onTakeback(remainingPlies = 0)
        assertEquals(Intent.EXPLAIN_WHY, d.onMove(insight(1, defends))?.intent)
    }

    @Test
    fun takebackKeepsTheWindowOfMovesThatRemain() {
        val d = director()
        d.onMove(insight(1, improves))
        d.onTakeback(remainingPlies = 2) // o lance 1 não foi desfeito
        assertEquals(null, d.onMove(insight(3, defends))?.takeIf { it.intent == Intent.EXPLAIN_WHY })
    }
}
