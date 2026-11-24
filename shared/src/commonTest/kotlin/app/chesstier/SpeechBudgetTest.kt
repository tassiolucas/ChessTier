package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.explain.MoveRef
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Frequência e erro grave do diretor (#183, #561): o coach escolhe quando falar, mas o erro grave sempre fala. */
class SpeechBudgetTest {
    private val improves = MoveExplanation.ImprovesPiece(PieceType.KNIGHT, "f3", Concept.DEVELOPS_MINOR)
    private val defends = MoveExplanation.Defends(PieceType.BISHOP, PieceType.PAWN, "e4")
    private val controls = MoveExplanation.ControlsSquare(PieceType.ROOK, listOf("d4"))
    private val threatens = MoveExplanation.Threatens(PieceType.KNIGHT, PieceType.QUEEN, "f5")

    private fun insight(
        ply: Int, why: MoveExplanation, isPlayer: Boolean = true,
        quality: MoveQuality = MoveQuality.GOOD, concept: Concept = Concept.CONTROLS_CENTER,
    ) = MoveInsight(
        ply = ply, mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK, isPlayer = isPlayer,
        piece = PieceType.KNIGHT, from = "g1", to = "f3", san = "Nf3", quality = quality,
        concepts = listOf(ConceptHit(concept)), missed = emptyList(), refutation = null,
        phase = CoachPhase.OPENING, explanations = listOf(why),
    )

    private fun director(mode: TeachMode, frequency: CoachFrequency = CoachFrequency.NORMAL) =
        CommentaryDirector(CoachVoice(), random = Random(3)).also { it.teachMode = mode; it.frequency = frequency }

    @Test
    fun unknownFrequencyIdFallsBackToNormal() {
        assertEquals(CoachFrequency.NORMAL, CoachFrequency.byId("zzz"))
        assertEquals(CoachFrequency.NORMAL, CoachFrequency.byId(null))
        assertEquals(CoachFrequency.MANY, CoachFrequency.byId("many"))
    }

    @Test
    fun playerBlunderIsAlwaysCommentedInsideTheWindow() {
        val d = director(TeachMode.BLUNDERS)
        d.onMove(insight(1, improves, concept = Concept.DEVELOPS_MINOR))
        val spec = d.onMove(insight(3, MoveExplanation.BetterWas(MoveRef(PieceType.KNIGHT, "g1", "f3"), Concept.DEVELOPS_MINOR), quality = MoveQuality.BLUNDER))
        assertEquals(3, spec?.insight?.ply, "a fala é sobre o erro do jogador: $spec")
        assertEquals(Intent.EXPLAIN_WHY, spec?.intent)
        assertEquals(MoveExplanation.BetterWas(MoveRef(PieceType.KNIGHT, "g1", "f3"), Concept.DEVELOPS_MINOR), spec?.why, "diz o que era melhor: $spec")
    }

}
