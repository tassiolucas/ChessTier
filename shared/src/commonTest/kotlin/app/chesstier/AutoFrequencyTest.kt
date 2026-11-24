package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.Intent
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.board.MockChessnutBoard
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Frequência do coach (#259): escolhida pelo jogador ou, no Automático, guiada pelos erros recentes. */
class AutoFrequencyTest {
    private fun insight(n: Int, quality: MoveQuality = MoveQuality.GOOD, vararg concepts: Concept) = MoveInsight(
        ply = 2 * n - 1, mover = Side.WHITE, isPlayer = true, piece = PieceType.PAWN, from = "a2", to = "a3", san = "a3",
        quality = quality, concepts = concepts.map { ConceptHit(it) }, missed = emptyList(), refutation = null,
        phase = CoachPhase.OPENING,
    )

    private fun auto() = CommentaryDirector(CoachVoice(), random = Random(5)).also { it.frequency = CoachFrequency.AUTO; it.opinions = true }

    private fun CommentaryDirector.play(qualities: List<MoveQuality>, from: Int = 1) =
        qualities.forEachIndexed { k, q -> onMove(insight(from + k, q)) }

    private val good = MoveQuality.GOOD
    private val bad = MoveQuality.MISTAKE

    @Test
    fun autoStartsAtNormal() {
        assertEquals(CoachFrequency.NORMAL, auto().effectiveFrequency)
        assertEquals(CoachFrequency.NORMAL, auto().also { it.play(listOf(good, good, good)) }.effectiveFrequency)
    }

    @Test
    fun twoErrorsInTheLastSixMovesRaiseToMany() {
        val d = auto().also { it.play(listOf(good, bad, good, good, bad)) }
        assertEquals(CoachFrequency.MANY, d.effectiveFrequency)
    }

    @Test
    fun aSingleErrorKeepsNormal() {
        val d = auto().also { it.play(listOf(good, bad, good, good, good, good)) }
        assertEquals(CoachFrequency.NORMAL, d.effectiveFrequency)
    }

    @Test
    fun aCleanStretchOfSixMovesLowersToFew() {
        val d = auto().also { it.play(List(6) { good }) }
        assertEquals(CoachFrequency.FEW, d.effectiveFrequency)
    }

    @Test
    fun errorsAgeOutOfTheWindowAndTheCoachCalmsDown() {
        val d = auto().also { it.play(listOf(bad, bad) + List(6) { good }) }
        assertEquals(CoachFrequency.FEW, d.effectiveFrequency)
    }

    @Test
    fun aHangingPieceCountsAsAnErrorWhateverTheQuality() {
        val d = auto()
        d.onMove(insight(1, good, Concept.HANGS_PIECE))
        d.onMove(insight(2, good, Concept.HANGS_PIECE))
        assertEquals(CoachFrequency.MANY, d.effectiveFrequency)
    }

    @Test
    fun hangingPieceIsCommentedOnTheSpotEvenWhenAutoIsAtFew() {
        val d = auto().also { it.play(List(6) { good }) }
        assertEquals(CoachFrequency.FEW, d.effectiveFrequency)
        assertEquals(Intent.HANGING, d.onMove(insight(7, good, Concept.HANGS_PIECE))?.intent)
    }

    @Test
    fun fixedChoiceIgnoresErrors() {
        val d = CommentaryDirector(CoachVoice(), random = Random(5)).also { it.frequency = CoachFrequency.FEW }
        d.play(listOf(bad, bad, bad))
        assertEquals(CoachFrequency.FEW, d.effectiveFrequency)
    }

    @Test
    fun newGameResetsTheAutoWindow() {
        val d = auto().also { it.play(listOf(bad, bad)) }
        d.reset()
        assertEquals(CoachFrequency.NORMAL, d.effectiveFrequency)
    }

    @Test
    fun choicePersistsAndTheDirectorAppliesIt() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo).also {
            it.initialize()
            it.setCoachFrequency(CoachFrequency.MANY)
        }
        val reopened = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo).also { it.initialize() }
        assertEquals("many", reopened.profile.value.coachFrequency)
        assertEquals(CoachFrequency.MANY, reopened.effectiveCoachFrequency)
    }

    @Test
    fun autoIsTheDefaultForANewProfile() = runTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard()).also { it.initialize() }
        assertEquals("auto", facade.profile.value.coachFrequency)
        assertEquals(CoachFrequency.NORMAL, facade.effectiveCoachFrequency)
    }
}
