package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Cenário dos 15 lances da #241: opinião a cada ~3 lances, 1ª correção perto do 5º, peça pendurada na hora. */
class OpinionCommentsTest {
    private fun insight(n: Int, vararg concepts: Concept, quality: MoveQuality = MoveQuality.GOOD) = MoveInsight(
        ply = 2 * n - 1, mover = Side.WHITE, isPlayer = true, piece = PieceType.PAWN, from = "a2", to = "a3", san = "a3",
        quality = quality, concepts = concepts.map { ConceptHit(it) }, missed = emptyList(), refutation = null,
        phase = CoachPhase.OPENING,
    )

    /** Lance do jogador n (1..15): peões e nada de peça em jogo até o 7º; o 14º deixa uma peça pendurada. */
    private fun scenario(n: Int): MoveInsight = when (n) {
        1 -> insight(n, Concept.CONTROLS_CENTER)
        7, 8, 9 -> insight(n, Concept.DEVELOPS_MINOR)
        10 -> insight(n, Concept.CASTLES)
        14 -> insight(n, Concept.HANGS_PIECE)
        else -> insight(n)
    }

    private fun play(
        frequency: CoachFrequency = CoachFrequency.NORMAL, moves: Int = 15, move: (Int) -> MoveInsight = ::scenario,
    ): Map<Int, UtteranceSpec> {
        val d = CommentaryDirector(CoachVoice(), random = Random(7)).also { it.frequency = frequency; it.opinions = true }
        return (1..moves).mapNotNull { n -> d.onMove(move(n))?.let { n to it } }.toMap()
    }

    private fun Map<Int, UtteranceSpec>.moves(intent: Intent) = filterValues { it.intent == intent }.keys.toList()

    @Test
    fun firstCorrectionComesNearTheFifthMoveAndThenPausesThreeMoves() {
        val spoken = play()
        val first = spoken.moves(Intent.CORRECT_FIRST)
        assertEquals(1, first.size, "uma única primeira correção: $first")
        assertTrue(first.single() in 4..6, "perto do 5º lance: $first")
        val after = spoken.filterKeys { it in first.single() + 1..first.single() + 2 }
        assertTrue(after.values.none { it.intent in setOf(Intent.CORRECT_FIRST, Intent.CORRECT_AGAIN) }, "pausa de ~3 lances")
        assertTrue(spoken.moves(Intent.CORRECT_AGAIN).isEmpty(), "o jogador desenvolveu: sem correção repetida")
        assertTrue(spoken.moves(Intent.CORRECT_ACK).size == 1, "reconhece quando o jogador corrige sozinho")
    }

    @Test
    fun repeatedCorrectionIsSingleAndLightWhenTheThemeStays() {
        val spoken = play(moves = 15) { n -> if (n == 14) scenario(14) else insight(n) }
        val first = spoken.moves(Intent.CORRECT_FIRST).single()
        val again = spoken.moves(Intent.CORRECT_AGAIN)
        assertEquals(listOf(first + 3), again, "uma só correção repetida, 3 lances depois")
    }

    @Test
    fun hangingPieceIsCommentedOnTheSameMove() {
        val spoken = play()
        assertEquals(Intent.HANGING, spoken[14]?.intent)
        assertEquals(2 * 14 - 1, spoken[14]?.insight?.ply)
    }

    // AC-TUT-02, critério 1 (#241): 15 lances sem erro grave têm de 4 a 6 comentários de opinião.
    @Test
    fun acTut02_opinionComesAboutEveryThreePlayerMoves() {
        val opinions = play().moves(Intent.OPINION)
        assertTrue(opinions.size in 4..6, "15 lances, uma opinião a cada ~3: $opinions")
        assertTrue(opinions.zipWithNext().all { (a, b) -> b - a >= 2 }, "sem opiniões coladas: $opinions")
    }

    @Test
    fun acTut02_opinionCarriesAnExistingCatalogGroup() {
        val details = play().filterValues { it.intent == Intent.OPINION }.values.map { it.detail }
        assertTrue(details.isNotEmpty() && details.all { it in app.chesstier.coach.director.Opinion.GROUPS }, "grupos: $details")
    }

    @Test
    fun acTut02_frequencyOptionScalesTheOpinions() {
        val few = play(CoachFrequency.FEW).moves(Intent.OPINION).size
        val normal = play(CoachFrequency.NORMAL).moves(Intent.OPINION).size
        val many = play(CoachFrequency.MANY).moves(Intent.OPINION).size
        assertTrue(few < normal && normal < many, "pouco < normal < muito: $few $normal $many")
    }

    @Test
    fun acTut02_coachWithoutTheBankNeverGivesOpinion() {
        val d = CommentaryDirector(CoachVoice(), random = Random(7)).also { it.opinions = false }
        val spoken = (1..15).mapNotNull { d.onMove(scenario(it)) }
        assertTrue(spoken.none { it.intent == Intent.OPINION })
    }
}
