package app.chesstier

import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CoachDirector
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PIN_ABSOLUTE
import app.chesstier.insight.PIN_RECOGNITION
import app.chesstier.insight.PieceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun insight(
    ply: Int,
    vararg concepts: Concept,
    quality: MoveQuality = MoveQuality.GOOD,
    isPlayer: Boolean = true,
    missed: List<Concept> = emptyList(),
    refutation: List<String>? = null,
    phase: CoachPhase = CoachPhase.OPENING,
    san: String = "Nf3",
) = MoveInsight(
    ply = ply,
    mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK,
    isPlayer = isPlayer,
    piece = PieceType.KNIGHT,
    from = "g1",
    to = "f3",
    san = san,
    quality = quality,
    concepts = concepts.map { ConceptHit(it, listOf("f3")) }.sortedByDescending { it.weight },
    missed = missed.map { ConceptHit(it, listOf("c3", "e4")) },
    refutation = refutation,
    phase = phase,
)

class CoachDirectorTest {
    @Test
    fun recognitionOnlyPinIsNeverPraised() {
        val d = CoachDirector(CoachVoice(), random = Random(1))
        val plain = insight(3, Concept.PIN).let { it.copy(concepts = listOf(ConceptHit(Concept.PIN, listOf("b5"), detail = PIN_RECOGNITION))) }
        assertTrue(d.onMove(plain)?.intent != Intent.PRAISE)
        val real = insight(5, Concept.PIN).let { it.copy(concepts = listOf(ConceptHit(Concept.PIN, listOf("b5"), detail = PIN_ABSOLUTE))) }
        assertEquals(Intent.PRAISE, CoachDirector(CoachVoice(), random = Random(1)).onMove(real)?.intent)
    }

    private fun director(voice: CoachVoice = CoachVoice(), seed: Int = 1) = CoachDirector(voice, random = Random(seed))

    @Test
    fun sameConceptIsNotCommentedOnConsecutiveMoves() {
        val d = director()
        val first = d.onMove(insight(1, Concept.CONTROLS_CENTER))
        assertEquals(Concept.CONTROLS_CENTER, first?.focus?.concept)
        val second = d.onMove(insight(2, Concept.CONTROLS_CENTER, isPlayer = false))
        assertNotEquals(Concept.CONTROLS_CENTER, second?.focus?.concept)
        val third = d.onMove(insight(3, Concept.CONTROLS_CENTER, Concept.DEVELOPS_MINOR))
        assertEquals(Concept.DEVELOPS_MINOR, third?.focus?.concept)
        // Depois do cooldown, pode voltar.
        val later = d.onMove(insight(5, Concept.CONTROLS_CENTER))
        assertEquals(Concept.CONTROLS_CENTER, later?.focus?.concept)
    }

    @Test
    fun blunderAlwaysSpeaksEvenInCooldown() {
        val d = director()
        d.onMove(insight(1, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER))
        repeat(5) { k ->
            val spec = d.onMove(insight(3 + 2 * k, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER))
            assertNotNull(spec, "blunder no lance ${3 + 2 * k} ficou sem fala")
            assertTrue(spec.intent in setOf(Intent.WARN, Intent.TEACH, Intent.MISSED))
            assertTrue(spec.priority >= 85)
        }
    }

    @Test
    fun blunderWithRefutationTeachesAtMostEveryFewMoves() {
        val d = director()
        val first = d.onMove(insight(5, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER, refutation = listOf("c8g4")))
        assertEquals(Intent.TEACH, first?.intent)
        val soon = d.onMove(insight(7, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER, refutation = listOf("c8g4")))
        assertEquals(Intent.WARN, soon?.intent)
        val later = d.onMove(insight(17, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER, refutation = listOf("c8g4")))
        assertEquals(Intent.TEACH, later?.intent)
    }

    @Test
    fun missedHangingBecomesMissed() {
        val spec = director().onMove(insight(9, quality = MoveQuality.MISTAKE, missed = listOf(Concept.MISSED_HANGING)))
        assertEquals(Intent.MISSED, spec?.intent)
        assertEquals(Concept.MISSED_HANGING, spec?.focus?.concept)
    }

    @Test
    fun strictnessDecidesInaccuracies() {
        val lenient = director(CoachVoice(strictness = 0f))
        val strict = director(CoachVoice(strictness = 1f))
        repeat(10) { k ->
            assertNull(lenient.onMove(insight(1 + 2 * k, quality = MoveQuality.INACCURACY))?.takeIf { it.intent == Intent.WARN })
            assertEquals(Intent.WARN, strict.onMove(insight(1 + 2 * k, quality = MoveQuality.INACCURACY))?.intent)
        }
    }

    @Test
    fun nameIsUsedInAtMostOneOfFiveUtterances() {
        val d = director(CoachVoice(warmth = 1f))
        val specs = (1..100).mapNotNull { d.onMove(insight(it, quality = MoveQuality.BLUNDER)) }
        val named = specs.count { it.addressByName }
        assertTrue(named in 1..specs.size / 5, "nome em $named de ${specs.size}")
        // Nunca duas seguidas com nome.
        assertTrue(specs.zipWithNext().none { (a, b) -> a.addressByName && b.addressByName })
    }

    @Test
    fun tacticsArePraisedAndOpponentThreatsAnnounced() {
        val d = director()
        assertEquals(Intent.PRAISE, d.onMove(insight(11, Concept.FORK, Concept.CHECK))?.intent)
        assertEquals(Intent.OPPONENT_THREAT, d.onMove(insight(12, Concept.PIN, isPlayer = false))?.intent)
        assertEquals(Intent.OPPONENT_SLIP, d.onMove(insight(14, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER, isPlayer = false))?.intent)
    }

    @Test
    fun openingIsNamedOnce() {
        val d = director()
        val hit = { ply: Int -> insight(ply).copy(concepts = listOf(ConceptHit(Concept.BOOK_OPENING, detail = "Italiana"))) }
        assertEquals(Intent.NAME_OPENING, d.onMove(hit(5))?.intent)
        assertNotEquals(Intent.NAME_OPENING, d.onMove(hit(7))?.intent)
    }

    @Test
    fun refinedOpeningNameIsNotAnnouncedRightAfterNamingIt() {
        val d = director()
        val hit = { ply: Int, name: String -> insight(ply).copy(concepts = listOf(ConceptHit(Concept.BOOK_OPENING, detail = name))) }
        assertEquals(Intent.NAME_OPENING, d.onMove(hit(3, "Italiana"))?.intent)
        // The full book renames the line on nearly every move; two NAME_OPENING in a row is a repeat.
        assertNotEquals(Intent.NAME_OPENING, d.onMove(hit(5, "Italiana: Clássica"))?.intent)
    }

    @Test
    fun anotherOpeningFamilyIsNamedRightAfterNamingTheFirst() {
        val d = director()
        val hit = { ply: Int, name: String -> insight(ply).copy(concepts = listOf(ConceptHit(Concept.BOOK_OPENING, detail = name))) }
        // 1.e4 e5 2.Cf3 Cc6 is the King's Knight Opening; 3.Bc4 turns it into the Italian Game: a new family, not a refinement.
        assertEquals(Intent.NAME_OPENING, d.onMove(hit(4, "Abertura do Rei Cavalo"))?.intent)
        val next = d.onMove(hit(5, "Abertura Italiana"))
        assertEquals(Intent.NAME_OPENING, next?.intent)
        assertEquals("Abertura Italiana", next?.focus?.detail)
    }

    @Test
    fun recordedGameHasNoConsecutiveRepeatOfIntentAndConcept() = runTest {
        // Partida Italiana de 36 meios-lances, analisada pelo motor material e pelos detectores.
        val moves = (
            "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 d7d6 e1g1 e8g8 b1d2 a7a6 c4b3 c5a7 " +
                "f1e1 c8e6 b3e6 f7e6 d2f1 d8e8 f1g3 e8g6 d1e2 a8d8 c1e3 a7e3 e2e3 f6g4 e3e2 g4f6 " +
                "a1d1 d6d5 e4d5 d8d5"
            ).split(' ')
        val queue = AnalysisQueue(MaterialAnalysisEngine())
        val d = director(CoachPersonas.Lia.voice, seed = 7)
        val spoken = mutableListOf<UtteranceSpec>()
        for (n in 1..moves.size) {
            val analysis = assertNotNull(queue.analyseLastMove(moves.take(n)), "lance ${moves[n - 1]}")
            val ins = InsightBuilder.build(analysis, isPlayer = n % 2 == 1, movesUci = moves.take(n))
            d.onMove(ins)?.let { spoken += it }
        }
        assertTrue(spoken.size >= 10, "o coach quase não falou: ${spoken.size}")
        spoken.zipWithNext().forEach { (a, b) ->
            assertTrue(
                a.intent != b.intent || a.focus?.concept != b.focus?.concept || a.intent in setOf(Intent.WARN, Intent.TEACH),
                "repetiu ${a.intent}/${a.focus?.concept} nos lances ${a.insight?.ply} e ${b.insight?.ply}",
            )
        }
    }
}

class DirectorSpeechGapsTest {
    private fun director(seed: Int, voice: CoachVoice = CoachVoice(strictness = 0.5f)) = CoachDirector(voice, random = Random(seed))

    @Test
    fun hangingPieceAlwaysSpeaksWhateverTheQuality() {
        for (quality in MoveQuality.entries) for (seed in 1..30) {
            val spec = director(seed).onMove(insight(5, Concept.HANGS_PIECE, quality = quality))
            assertNotNull(spec, "calou com $quality e semente $seed")
            assertTrue(spec.intent == Intent.WARN || spec.intent == Intent.TEACH, "${spec.intent}")
            assertTrue(spec.priority >= 85)
        }
    }

    @Test
    fun hangingPieceOfTheOpponentIsNotAPlayerWarning() {
        val spec = director(1).onMove(insight(6, Concept.HANGS_PIECE, quality = MoveQuality.INACCURACY, isPlayer = false))
        assertTrue(spec == null || spec.intent == Intent.OPPONENT_SLIP)
    }

    @Test
    fun quietPlayerMoveEventuallyGetsALowPriorityPhaseTip() {
        val d = director(1, CoachVoice(humor = 0f, warmth = 0f))
        val tip = (1..40 step 2).firstNotNullOfOrNull { d.onMove(insight(it, phase = CoachPhase.MIDDLEGAME)) }
        assertNotNull(tip)
        assertEquals(Intent.PHASE_TIP, tip.intent)
        assertEquals(CoachPhase.MIDDLEGAME.name, tip.detail)
        assertTrue(tip.priority < 30)
    }

    @Test
    fun phaseTipRespectsCooldownAndYieldsToMoreImportantSpeech() {
        val d = director(1, CoachVoice(humor = 0f, warmth = 0f))
        val first = (1..40 step 2).first { d.onMove(insight(it)) ?.intent == Intent.PHASE_TIP }
        val next = (first + 2..first + 8 step 2).mapNotNull { d.onMove(insight(it)) }
        assertTrue(next.none { it.intent == Intent.PHASE_TIP }, "tip dentro do cooldown")
        val busy = director(1, CoachVoice(humor = 0f, warmth = 0f))
        val spoken = (1..40 step 2).mapNotNull { busy.onMove(insight(it, Concept.FORK, quality = MoveQuality.BLUNDER)) }
        assertTrue(spoken.none { it.intent == Intent.PHASE_TIP })
    }

    @Test
    fun resetBetweenGamesBringsBackTheTipAndTheCooldowns() {
        val d = director(1, CoachVoice(humor = 0f, warmth = 0f))
        val before = (1..40 step 2).first { d.onMove(insight(it))?.intent == Intent.PHASE_TIP }
        d.reset()
        val after = (1..40 step 2).first { d.onMove(insight(it))?.intent == Intent.PHASE_TIP }
        assertEquals(before, after)
    }

    @Test
    fun withoutAnalysisThePlayerMoveGetsASimpleComment() {
        val d = director(1, CoachVoice(humor = 0f, warmth = 0f))
        val capture = d.onMove(insight(5, san = "Nxe5"), analysed = false)
        assertEquals(Intent.PLAIN_COMMENT, capture?.intent)
        assertEquals("CAPTURE", capture?.detail)
        assertEquals("CHECK", d.onMove(insight(11, san = "Qh5+"), analysed = false)?.detail)
        assertEquals("CASTLE", d.onMove(insight(17, san = "O-O"), analysed = false)?.detail)
    }

    @Test
    fun withoutAnalysisAHangingPieceStillGetsTheWarning() {
        val spec = director(1).onMove(insight(5, Concept.HANGS_PIECE), analysed = false)
        assertEquals(Intent.WARN, spec?.intent)
    }

    @Test
    fun opponentExplanationsRepeatEvenAfterTheLimit() {
        val d = director(1, CoachVoice(humor = 0f))
        val intents = (2..16 step 4).map { d.onMove(insight(it, Concept.CONTROLS_CENTER, isPlayer = false))?.intent }
        assertTrue(intents.all { it == Intent.OPPONENT_INTENT }, "$intents")
    }
}

class BasicCoachWriterTest {
    @Test
    fun everyIntentHasText() = runTest {
        val writer = BasicCoachWriter()
        val ctx = WriterContext("Tássio", CoachPersonas.Lia)
        val ins = insight(5, Concept.FORK)
        for (intent in Intent.entries) {
            val focus = when (intent) {
                Intent.NAME_OPENING -> ConceptHit(Concept.BOOK_OPENING, detail = "Italiana")
                else -> ConceptHit(Concept.FORK, listOf("c7"), listOf(PieceType.KNIGHT))
            }
            val text = writer.write(UtteranceSpec(intent, ins, focus, detail = "vitoria:xeque-mate"), ctx)
            assertTrue(!text.isNullOrBlank(), "sem texto para $intent")
        }
        val named = writer.write(UtteranceSpec(Intent.TAKEBACK, addressByName = true), ctx)
        assertTrue(named!!.startsWith("Tássio, "))
    }
}

private class Replies(vararg moves: String) : ChessEngine {
    private val q = ArrayDeque(moves.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class FacadeDirectorTest {
    @Test
    fun movesFlowThroughDirectorIntoTheFeedInOrder() = runTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Replies("e7e5", "b8c6"), analyst = MaterialAnalysisEngine(1))
        val collected = mutableListOf<UtteranceSpec>()
        val job = async(Dispatchers.Default) { facade.utterances.collect { collected += it } }
        withContext(Dispatchers.Default) { kotlinx.coroutines.delay(100) }
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        facade.simulateUci("g1f3")
        withContext(Dispatchers.Default) { withTimeout(10_000) { facade.insights.first { it.size == 4 } } }
        withContext(Dispatchers.Default) { kotlinx.coroutines.delay(200) }
        job.cancel()
        assertEquals(Intent.START, collected.first().intent)
        val plies = collected.mapNotNull { it.insight?.ply }
        assertEquals(plies.sorted(), plies, "falas fora de ordem: $plies")
        assertTrue(facade.coachFeed.value.isNotEmpty())
    }

    @Test
    fun coachStillCommentsTheMoveWhenAnalysisFails() = runTest {
        val broken = object : app.chesstier.analysis.AnalysisEngine {
            override val name = "quebrado"
            override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): app.chesstier.analysis.PositionAnalysis =
                error("motor fora do ar")
        }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Replies("e7e5"), analyst = broken)
        withContext(Dispatchers.Default) {
            // UNDISPATCHED: o coletor já está assinado quando o lance é jogado (sem delay, sem lista compartilhada).
            val comment = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                withTimeout(10_000) { facade.utterances.first { it.insight?.ply == 1 } }
            }
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("e2e4")
            val spec = comment.await()
            assertEquals(Intent.PLAIN_COMMENT, spec.intent, "coach mudo ou fala errada sem análise")
        }
    }
}
