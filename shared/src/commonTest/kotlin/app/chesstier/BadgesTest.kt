package app.chesstier

import kotlin.random.Random
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.badge.BadgeEvent
import app.chesstier.badge.BadgePolicy
import app.chesstier.badge.BadgeThrottle
import app.chesstier.badge.ConceptCatalog
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.writer.parseTermMarks
import app.chesstier.coach.writer.stripTermMarks
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.glossary.Glossary
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PIN_RECOGNITION
import app.chesstier.insight.PieceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun badgeInsight(
    concepts: List<Concept>,
    isPlayer: Boolean = true,
    quality: MoveQuality = MoveQuality.GOOD,
    to: String = "f5",
) = MoveInsight(
    ply = 3,
    mover = Side.WHITE,
    isPlayer = isPlayer,
    piece = PieceType.PAWN,
    from = "e4",
    to = to,
    san = "exf5",
    quality = quality,
    concepts = concepts.map { ConceptHit(it, listOf(to)) }.sortedByDescending { it.weight },
    missed = emptyList(),
    refutation = null,
    phase = CoachPhase.OPENING,
)

class BadgePolicyTest {
    @Test
    fun recognitionOnlyPinGivesNoBadge() {
        val i = badgeInsight(listOf(Concept.PIN)).let { it.copy(concepts = listOf(ConceptHit(Concept.PIN, listOf("b5"), detail = PIN_RECOGNITION))) }
        assertNull(BadgePolicy.pick(i))
    }

    @Test
    fun playerGoodMoveWithRewardableConceptGetsBadge() {
        assertEquals(Concept.CAPTURES_HANGING, BadgePolicy.pick(badgeInsight(listOf(Concept.CAPTURES_HANGING)))?.concept)
    }

    @Test
    fun opponentMoveNeverGetsBadge() {
        assertNull(BadgePolicy.pick(badgeInsight(listOf(Concept.CAPTURES_HANGING), isPlayer = false)))
    }

    @Test
    fun badMovesNeverGetBadge() {
        for (q in listOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)) {
            assertNull(BadgePolicy.pick(badgeInsight(listOf(Concept.CAPTURES_HANGING), quality = q)), "$q")
        }
        for (q in listOf(MoveQuality.BOOK, MoveQuality.ONLY_MOVE, MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.GOOD)) {
            assertNotNull(BadgePolicy.pick(badgeInsight(listOf(Concept.FORK), quality = q)), "$q")
        }
    }

    @Test
    fun mistakesAndHabitsAreNeverRewarded() {
        val never = listOf(
            Concept.HANGS_PIECE, Concept.EARLY_QUEEN, Concept.SAME_PIECE_TWICE,
            Concept.DOUBLED_PAWN_CREATED, Concept.MISSED_HANGING, Concept.CHECK,
        )
        for (c in never) assertNull(BadgePolicy.pick(badgeInsight(listOf(c))), c.id)
    }

    @Test
    fun heaviestRewardableConceptWinsAndIsTheOnlyBadge() {
        val hit = BadgePolicy.pick(badgeInsight(listOf(Concept.CONTROLS_CENTER, Concept.FORK, Concept.CAPTURES_HANGING, Concept.HANGS_PIECE)))
        assertEquals(Concept.CAPTURES_HANGING, hit?.concept)
    }

    @Test
    fun everyRewardableConceptHasAPortugueseLabel() {
        for (c in ConceptCatalog.rewardable) assertTrue(ConceptCatalog.badgeLabel(c).isNotBlank())
        assertEquals("Capturando peças soltas", ConceptCatalog.badgeLabel("captures_hanging"))
    }
}

class TermMarksParserTest {
    @Test
    fun plainTextHasNoSpans() {
        val parsed = parseTermMarks("Bom lance.")
        assertEquals("Bom lance.", parsed.plain)
        assertTrue(parsed.spans.isEmpty())
    }

    @Test
    fun spansPointIntoTheCleanText() {
        val text = "Controle o [[centro]] e faça o [[roque]] logo."
        val parsed = parseTermMarks(text)
        assertEquals(stripTermMarks(text), parsed.plain)
        assertEquals(listOf("centro", "roque"), parsed.spans.map { it.term })
        for (s in parsed.spans) assertEquals(s.term, parsed.plain.substring(s.start, s.end))
    }

    @Test
    fun termAtTheStartAndEnd() {
        val parsed = parseTermMarks("[[Garfo]]! Que [[cravada]]")
        assertEquals("Garfo! Que cravada", parsed.plain)
        assertEquals(0, parsed.spans[0].start)
        assertEquals(parsed.plain.length, parsed.spans[1].end)
    }

    @Test
    fun unpairedBracketsDisappearWithoutBecomingTerms() {
        val parsed = parseTermMarks("Olha [[isso e [[centro]] ali]]")
        assertEquals(stripTermMarks("Olha [[isso e [[centro]] ali]]"), parsed.plain)
        for (s in parsed.spans) assertEquals(s.term, parsed.plain.substring(s.start, s.end))
    }

    @Test
    fun glossaryFindsTermsInAnyCaseAndByAlias() {
        assertEquals("Garfo", Glossary.find("Garfo")?.title)
        assertEquals(Glossary.find("peça solta"), Glossary.find("Peça Solta"))
        assertEquals(Glossary.find("peões dobrados"), Glossary.find("dobrados"))
        assertNull(Glossary.find("inexistente"))
    }

    @Test
    fun everyConceptTermHasAnEntryWithDefinitionAndLesson() {
        for (c in Concept.entries) {
            val entry = assertNotNull(Glossary.find(c.term), "sem verbete para '${c.term}' (${c.id})")
            assertTrue(entry.definition.length in 30..260, "definição de '${c.term}'")
        }
    }

    @Test
    fun lessonIdOnlyPointsToALessonThatExists() {
        val known = app.chesstier.training.LessonCatalog.allIds()
        for (e in Glossary.entries) assertTrue(e.lessonId.isEmpty() || e.lessonId in known, "verbete '${e.term}' aponta para aula inexistente")
    }

    @Test
    fun lessonIdFilteringKeepsOnlyTheIdsOfTheGivenCatalog() {
        val catalog = setOf(Concept.CONTROLS_CENTER.lesson)
        val withLesson = Glossary.entries.filter { it.lessonIdIn(catalog).isNotEmpty() }
        assertTrue(withLesson.isNotEmpty() && withLesson.all { it.concept == Concept.CONTROLS_CENTER }, "mantidos: ${withLesson.map { it.term }}")
        assertTrue(withLesson.all { it.lessonIdIn(catalog) == Concept.CONTROLS_CENTER.lesson })
        val others = Glossary.entries.filter { it.concept != null && it.concept != Concept.CONTROLS_CENTER }
        assertTrue(others.isNotEmpty() && others.all { it.lessonIdIn(catalog).isEmpty() })
        assertTrue(Glossary.entries.all { it.lessonIdIn(emptySet()).isEmpty() })
    }
}

class ConceptUsesTest {
    @Test
    fun usesAreCountedAndPersistedInTheStore() = runTest {
        val store = InMemoryKeyValueStore()
        val repo = LocalProgressRepository(store)
        assertTrue(repo.conceptUses().isEmpty())
        assertEquals(1, repo.recordConceptUse("fork"))
        assertEquals(2, repo.recordConceptUse("fork"))
        assertEquals(1, repo.recordConceptUse("castles"))
        val reopened = LocalProgressRepository(store)
        assertEquals(mapOf("fork" to 2, "castles" to 1), reopened.conceptUses())
        assertEquals(3, reopened.recordConceptUse("fork"))
    }
}

private class ScriptedReplies(vararg moves: String) : ChessEngine {
    private val q = ArrayDeque(moves.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class FacadeBadgeTest {
    // 1. e4 f5 (o peão f5 fica solto) 2. exf5: capturar peça solta.
    private fun newFacade(replies: ScriptedReplies, progress: InMemoryProgressRepository = InMemoryProgressRepository()) =
        TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = replies, progress = progress, analyst = MaterialAnalysisEngine(1))

    @Test
    fun capturingAHangingPieceEmitsABadgeOnTheRightSquareAndOnlyFirstTimeOnce() = runTest {
        val facade = newFacade(ScriptedReplies("f7f5", "e7e6", "f7f5", "e7e6"))
        val badges = mutableListOf<BadgeEvent>()
        val job = async(Dispatchers.Default) { facade.badges.collect { badges += it } }
        withContext(Dispatchers.Default) { delay(100) }

        suspend fun playGame() {
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("e2e4")
            withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 2 } } }
            facade.simulateUci("e4f5")
            withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 4 } } }
            withContext(Dispatchers.Default) { delay(200) }
        }

        playGame()
        val first = badges.single { it.conceptId == "captures_hanging" }
        assertEquals("f5", first.square)
        assertEquals(3, first.ply)
        assertTrue(first.firstTime)

        // Nova partida, mesmo progresso: nada é "primeira vez" e o selo comum de e4 (ply 1) segura o de exf5 (ply 3).
        val before = badges.size
        playGame()
        val second = badges.drop(before)
        assertTrue(second.isNotEmpty() && second.none { it.firstTime }, "segunda partida: $second")
        assertTrue(second.none { it.conceptId == "captures_hanging" }, "limite de selo comum: $second")
        // Nenhum selo para os lances do oponente (plies pares).
        assertTrue(badges.all { it.ply % 2 == 1 }, "selos: $badges")
        job.cancel()
    }

    // Abertura de livro do jogador: e4 (ply 1), Cf3 (3), Bc4 (5), O-O (7). O oponente responde em ply par.
    private val bookReplies = arrayOf("e7e5", "b8c6", "g8f6", "f8c5")
    private val bookMoves = listOf("e2e4", "g1f3", "f1c4", "e1g1")

    private suspend fun playBook(facade: TrainingFacade, count: Int) {
        facade.startGame(PlayerColor.WHITE)
        for (i in 0 until count) {
            facade.simulateUci(bookMoves[i])
            withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 2 * (i + 1) } } }
        }
        withContext(Dispatchers.Default) { delay(200) }
    }

    private fun routineIn(badges: List<BadgeEvent>) = badges.filter { ConceptCatalog.isRoutine(Concept.byId(it.conceptId)!!) }

    @Test
    fun routineSealsInTheBookOpeningRespectTheGapButFirstTimeAndTacticalOnesShow() = runTest {
        val progress = InMemoryProgressRepository()
        // Selos de rotina já ganhos: os comuns passam pelo limite; o de primeira vez (peça solta) segue livre.
        ConceptCatalog.routine.forEach { progress.recordConceptUse(it.id) }
        val facade = newFacade(ScriptedReplies(*bookReplies), progress)
        val badges = mutableListOf<BadgeEvent>()
        val job = async(Dispatchers.Default) { facade.badges.collect { badges += it } }
        withContext(Dispatchers.Default) { delay(100) }
        playBook(facade, 4)
        job.cancel()
        val routine = routineIn(badges)
        assertTrue(routine.isNotEmpty(), "ao menos um selo de rotina: $badges")
        assertTrue(routine.none { it.firstTime })
        assertTrue(routine.zipWithNext().all { (a, b) -> b.ply - a.ply >= BadgeThrottle.DEFAULT_PLY_GAP }, "intervalo: $routine")
        assertTrue(routine.size < 4, "o limite tem de suprimir algum selo: $routine")
    }

    @Test
    fun routineSealFirstTimeAndTacticalSealAreNotThrottled() = runTest {
        // Sem histórico: o 1º selo de cada rotina é "primeira vez" e passa mesmo colado nos outros.
        val facade = newFacade(ScriptedReplies("f7f5", "e7e6"))
        val badges = mutableListOf<BadgeEvent>()
        val job = async(Dispatchers.Default) { facade.badges.collect { badges += it } }
        withContext(Dispatchers.Default) { delay(100) }
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 2 } } }
        facade.simulateUci("e4f5")
        withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 4 } } }
        withContext(Dispatchers.Default) { delay(200) }
        job.cancel()
        assertTrue(routineIn(badges).all { it.firstTime }, "selos: $badges")
        assertTrue(routineIn(badges).isNotEmpty(), "selo de primeira vez de rotina: $badges")
        assertTrue(badges.any { it.conceptId == "captures_hanging" }, "selo tático (peça solta): $badges")
    }

    @Test
    fun commonTacticalSealRespectsTheSameGapAsTheOpeningRoutine() = runTest {
        val progress = InMemoryProgressRepository()
        // Tudo já ganho: só selos comuns. e4 (ply 1) dá selo de rotina; exf5 (ply 3) é tático e cai dentro do intervalo.
        (ConceptCatalog.routine.map { it.id } + "captures_hanging").forEach { progress.recordConceptUse(it) }
        val facade = newFacade(ScriptedReplies("f7f5", "e7e6"), progress)
        val badges = mutableListOf<BadgeEvent>()
        val job = async(Dispatchers.Default) { facade.badges.collect { badges += it } }
        withContext(Dispatchers.Default) { delay(100) }
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 2 } } }
        facade.simulateUci("e4f5")
        withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 4 } } }
        withContext(Dispatchers.Default) { delay(200) }
        job.cancel()
        assertTrue(badges.any { it.ply == 1 }, "selo comum no ply 1: $badges")
        assertTrue(badges.none { it.conceptId == "captures_hanging" }, "selo tático comum dentro do intervalo: $badges")
    }

    @Test
    fun aNewGameStartsWithAFreshGapEvenWhenItsFirstPlyIsNotBelowTheLastOne() = runTest {
        val progress = InMemoryProgressRepository()
        ConceptCatalog.routine.forEach { progress.recordConceptUse(it.id) }
        val facade = newFacade(ScriptedReplies(*bookReplies, *bookReplies), progress)
        val badges = mutableListOf<BadgeEvent>()
        val job = async(Dispatchers.Default) { facade.badges.collect { badges += it } }
        withContext(Dispatchers.Default) { delay(100) }
        playBook(facade, 1) // termina com o último selo comum no ply 1
        val firstGame = routineIn(badges).size
        playBook(facade, 1) // partida nova: o selo no ply 1 não pode ser suprimido pelo ply 1 da anterior
        job.cancel()
        assertEquals(2 * firstGame, routineIn(badges).size, "selos: $badges")
        assertTrue(firstGame >= 1)
    }

    @Test
    fun conceptAlreadyEarnedIsNotFirstTime() = runTest {
        val progress = InMemoryProgressRepository()
        progress.recordConceptUse("captures_hanging")
        val facade = newFacade(ScriptedReplies("f7f5", "e7e6"), progress)
        val badges = mutableListOf<BadgeEvent>()
        val job = async(Dispatchers.Default) { facade.badges.collect { badges += it } }
        withContext(Dispatchers.Default) { delay(100) }
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 2 } } }
        facade.simulateUci("e4f5")
        withContext(Dispatchers.Default) { withTimeout(15_000) { facade.insights.first { it.size == 4 } } }
        withContext(Dispatchers.Default) { delay(200) }
        job.cancel()
        val b = badges.single { it.conceptId == "captures_hanging" }
        assertTrue(!b.firstTime)
        assertEquals(2, progress.conceptUses()["captures_hanging"])
    }
}
