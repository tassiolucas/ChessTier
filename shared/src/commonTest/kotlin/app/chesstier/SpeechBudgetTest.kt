package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CoachDirector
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

/** Teto de falas do porquê (#183): o coach escolhe quando falar, não comenta todo lance. */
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
        CoachDirector(CoachVoice(), random = Random(3)).also { it.teachMode = mode; it.frequency = frequency }

    /** 10 lances do jogador (plies ímpares) com razões variadas e conceitos distintos; devolve as falas EXPLAIN_WHY. */
    private fun whySpeeches(mode: TeachMode, frequency: CoachFrequency = CoachFrequency.NORMAL): List<Int> {
        val d = director(mode, frequency)
        val reasons = listOf(improves, defends, controls)
        val concepts = Concept.entries.filter { it.category == Concept.Category.OPENING && it != Concept.BOOK_OPENING }
        return (0 until 10).mapNotNull { n ->
            val ply = 2 * n + 1
            d.onMove(insight(ply, reasons[n % 3], concept = concepts[n % concepts.size]))?.takeIf { it.intent == Intent.EXPLAIN_WHY }?.let { ply }
        }
    }

    @Test
    fun alwaysModeSpeaksTheReasonAtMostOncePerThreePlayerMoves() {
        val spoken = whySpeeches(TeachMode.ALWAYS)
        assertTrue(spoken.isNotEmpty(), "ainda fala o porquê de vez em quando")
        assertTrue(spoken.size <= 4, "10 lances, no máximo 4 falas do porquê: $spoken")
        assertTrue(spoken.zipWithNext().all { (a, b) -> b - a >= 6 }, "janela de 3 lances: $spoken")
    }

    @Test
    fun frequencyOptionScalesTheWhyWindow() {
        val few = whySpeeches(TeachMode.ALWAYS, CoachFrequency.FEW)
        val normal = whySpeeches(TeachMode.ALWAYS, CoachFrequency.NORMAL)
        val many = whySpeeches(TeachMode.ALWAYS, CoachFrequency.MANY)
        assertTrue(few.isNotEmpty())
        assertTrue(few.zipWithNext().all { (a, b) -> b - a >= 12 }, "pouco: janela de 6 lances: $few")
        assertTrue(many.zipWithNext().all { (a, b) -> b - a >= 3 }, "muito: janela de 2 lances: $many")
        assertTrue(few.size < normal.size && normal.size < many.size, "pouco < normal < muito: $few / $normal / $many")
    }

    @Test
    fun unknownFrequencyIdFallsBackToNormal() {
        assertEquals(CoachFrequency.NORMAL, CoachFrequency.byId("zzz"))
        assertEquals(CoachFrequency.NORMAL, CoachFrequency.byId(null))
        assertEquals(CoachFrequency.MANY, CoachFrequency.byId("many"))
    }

    @Test
    fun blundersModeIsQuieterThanAlways() {
        val spoken = whySpeeches(TeachMode.BLUNDERS)
        assertTrue(spoken.isNotEmpty())
        assertTrue(spoken.size <= 2, "no máximo 2 falas em 10 lances: $spoken")
    }

    @Test
    fun theSameReasonIsNotRepeatedOnConsecutiveSpeeches() {
        val d = director(TeachMode.ALWAYS)
        val first = d.onMove(insight(1, improves, concept = Concept.DEVELOPS_MINOR))
        val second = d.onMove(insight(9, improves, concept = Concept.CASTLES))
        assertEquals(Intent.EXPLAIN_WHY, first?.intent)
        assertTrue(second?.intent != Intent.EXPLAIN_WHY || second.why != improves, "mesma razão em falas seguidas: $second")
    }

    @Test
    fun opponentThreatIsAlwaysCommentedEvenInsideTheWindow() {
        val d = director(TeachMode.BLUNDERS)
        d.onMove(insight(1, improves, concept = Concept.DEVELOPS_MINOR))
        listOf(2, 4, 6).forEach { ply ->
            val spec = d.onMove(insight(ply, threatens, isPlayer = false, concept = Concept.CONTROLS_CENTER))
            assertEquals(Intent.EXPLAIN_WHY, spec?.intent, "ameaça no ply $ply")
        }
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

    @Test
    fun newPositionalIdeaBeatsTheWhyWindowInEveryFrequency() {
        for (freq in listOf(CoachFrequency.FEW, CoachFrequency.NORMAL, CoachFrequency.MANY)) {
            val d = director(TeachMode.ALWAYS, freq)
            d.onMove(insight(1, improves, concept = Concept.DEVELOPS_MINOR)) // abre a janela do porquê
            val ideas = listOf(Concept.KNIGHT_OUTPOST, Concept.BISHOP_PAIR_GAINED, Concept.SEMI_OPEN_FILE)
            val spoken = ideas.mapIndexed { n, c -> d.onMove(insight(3 + 2 * n, defends, concept = c))?.focus?.concept }
            assertEquals(ideas, spoken, "$freq: uma ideia nova por lance, mesmo dentro da janela")
        }
    }
}
