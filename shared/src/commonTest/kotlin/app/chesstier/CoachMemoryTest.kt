package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.Intent
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.memory.CoachMemory
import app.chesstier.memory.MemoryEvent
import app.chesstier.memory.PlayerStats
import app.chesstier.memory.StatsUpdater
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun mi(ply: Int, quality: MoveQuality, concepts: List<Concept> = emptyList(), missed: List<Concept> = emptyList(), player: Boolean = true) =
    MoveInsight(
        ply, if (ply % 2 == 1) Side.WHITE else Side.BLACK, player, PieceType.BISHOP, "f1", "c4", "Bc4", quality,
        concepts.map { ConceptHit(it, listOf("c4")) }, missed.map { ConceptHit(it, listOf("c4")) }, null, CoachPhase.OPENING,
    )

private val hangingGame = listOf(
    mi(5, MoveQuality.BLUNDER, listOf(Concept.HANGS_PIECE)),
    mi(7, MoveQuality.GOOD, listOf(Concept.DEVELOPS_MINOR)),
    mi(8, MoveQuality.BLUNDER, listOf(Concept.HANGS_PIECE), player = false), // do oponente: não conta
)
private val cleanGame = listOf(mi(5, MoveQuality.BEST, listOf(Concept.CASTLES)))

class StatsUpdaterTest {
    @Test
    fun repeatedMistakeAcrossGamesBecomesRecurring() {
        val one = StatsUpdater.apply(PlayerStats(), hangingGame, "Italiana", 0.0).stats
        assertTrue(StatsUpdater.recurring(one).isEmpty(), "uma ocorrência ainda não é recorrente")
        val two = StatsUpdater.apply(one, hangingGame, "Italiana", 0.0).stats
        assertEquals(listOf(Concept.HANGS_PIECE), StatsUpdater.recurring(two))
        assertEquals(2, two.conceptStats["hangs_piece"]!!.totalMisses)
        assertEquals(2, two.conceptStats["develops_minor"]!!.games)
        assertEquals("Italiana", StatsUpdater.favoriteOpening(two))
    }

    @Test
    fun oldGamesWeighLess() {
        var s = StatsUpdater.apply(PlayerStats(), hangingGame, null, 0.0).stats
        repeat(5) { s = StatsUpdater.apply(s, cleanGame, null, 1.0).stats }
        assertTrue(s.conceptStats["hangs_piece"]!!.misses < 0.7)
    }

    @Test
    fun threeCleanGamesAfterRecurringIsAnImprovement() {
        var s = PlayerStats()
        repeat(2) { s = StatsUpdater.apply(s, hangingGame, null, 0.0).stats }
        val events = mutableListOf<MemoryEvent>()
        repeat(3) { StatsUpdater.apply(s, cleanGame, null, 1.0).also { u -> s = u.stats; events += u.events } }
        assertEquals(listOf<MemoryEvent>(MemoryEvent.Improvement(Concept.HANGS_PIECE, 3)), events)
        // O erro voltou: zera a sequência.
        s = StatsUpdater.apply(s, hangingGame, null, 0.0).stats
        assertEquals(0, s.conceptStats["hangs_piece"]!!.cleanStreak)
    }

    @Test
    fun statsPersistInTheLocalRepository() = runTest {
        val store = InMemoryKeyValueStore()
        val stats = StatsUpdater.apply(PlayerStats(), hangingGame, "Siciliana", 0.5).stats
        LocalProgressRepository(store).saveStats(stats)
        assertEquals(stats, LocalProgressRepository(store).getStats())
    }
}

class DirectorMemoryTest {
    private val memory = CoachMemory(recurring = listOf(Concept.HANGS_PIECE), gamesCounted = 5)

    @Test
    fun recurringMistakeIsCalledOutOncePerGame() {
        val d = CommentaryDirector(CoachVoice(), random = Random(3)).also { it.setMemory(memory) }
        d.onGameStart(resumed = false)
        assertEquals(Intent.RECURRING_MISTAKE, d.onMove(mi(5, MoveQuality.MISTAKE, listOf(Concept.HANGS_PIECE)))?.intent)
        assertEquals(Intent.WARN, d.onMove(mi(11, MoveQuality.MISTAKE, listOf(Concept.HANGS_PIECE)))?.intent) // E1: um erro 4 plies depois do outro ficaria em silêncio
        d.onGameStart(resumed = false) // nova partida
        assertEquals(Intent.RECURRING_MISTAKE, d.onMove(mi(5, MoveQuality.MISTAKE, listOf(Concept.HANGS_PIECE)))?.intent)
    }

    private val earlyQueen = CoachMemory(recurring = listOf(Concept.EARLY_QUEEN), gamesCounted = 5)

    private fun directorWith(m: CoachMemory) =
        CommentaryDirector(CoachVoice(), random = Random(3)).also { it.setMemory(m); it.onGameStart(resumed = false) }

    @Test
    fun excellentMoveCarryingRecurringConceptRemindsInsteadOfPraising() {
        val d = directorWith(earlyQueen)
        val spec = d.onMove(mi(3, MoveQuality.EXCELLENT, listOf(Concept.PIN, Concept.EARLY_QUEEN)))
        assertEquals(Intent.RECURRING_MISTAKE, spec?.intent)
        assertEquals(Concept.EARLY_QUEEN, spec?.focus?.concept)
    }

    @Test
    fun recurringConceptIsSaidOncePerGameAndNeverPraisedOnThatMove() {
        val d = directorWith(earlyQueen)
        d.onMove(mi(3, MoveQuality.EXCELLENT, listOf(Concept.PIN, Concept.EARLY_QUEEN)))
        val again = d.onMove(mi(9, MoveQuality.EXCELLENT, listOf(Concept.PIN, Concept.EARLY_QUEEN)))
        assertTrue(again?.intent != Intent.PRAISE, "elogiou o lance com erro recorrente: $again")
        d.onGameStart(resumed = false) // nova partida: lembra de novo
        assertEquals(Intent.RECURRING_MISTAKE, d.onMove(mi(3, MoveQuality.EXCELLENT, listOf(Concept.EARLY_QUEEN)))?.intent)
    }

    @Test
    fun recurringMistakeBeatsPlainCommentWhenThereIsNoAnalysis() {
        val d = directorWith(earlyQueen)
        val spec = d.onMove(mi(3, MoveQuality.GOOD, listOf(Concept.EARLY_QUEEN)), analysed = false)
        assertEquals(Intent.RECURRING_MISTAKE, spec?.intent)
        // Já lembrado nesta partida: cai no comentário simples, nunca em elogio.
        val next = d.onMove(mi(9, MoveQuality.GOOD, listOf(Concept.EARLY_QUEEN)), analysed = false)
        assertTrue(next?.intent != Intent.PRAISE, "$next")
    }

    @Test
    fun recurringMistakeComesBeforeTeachOnABadMove() {
        val d = directorWith(memory)
        val bad = mi(5, MoveQuality.BLUNDER, listOf(Concept.HANGS_PIECE)).copy(refutation = listOf("d8h4"))
        assertEquals(Intent.RECURRING_MISTAKE, d.onMove(bad)?.intent)
        // Sem lembrança pendente, o momento de ensino volta a valer.
        assertEquals(Intent.TEACH, d.onMove(bad.copy(ply = 21))?.intent)
    }

    @Test
    fun sessionFocusOnlyWithEnoughData() {
        val d = CommentaryDirector(CoachVoice(), random = Random(1)).also { it.setMemory(memory) }
        val start = d.onGameStart(resumed = false)
        assertEquals(Intent.SESSION_FOCUS, start.intent)
        assertEquals(Concept.HANGS_PIECE, start.focus?.concept)
        val fresh = CommentaryDirector(CoachVoice(), random = Random(1)).also { it.setMemory(memory.copy(gamesCounted = 1)) }
        assertEquals(Intent.START, fresh.onGameStart(resumed = false).intent)
        assertEquals(Intent.RESUME, d.onGameStart(resumed = true).intent)
    }

    @Test
    fun improvementSpec() {
        val spec = CommentaryDirector(random = Random(1)).onImprovement(Concept.HANGS_PIECE, 3)
        assertEquals(Intent.IMPROVEMENT, spec.intent)
        assertEquals("3", spec.detail)
    }
}
