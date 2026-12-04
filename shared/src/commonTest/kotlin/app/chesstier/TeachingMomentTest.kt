package app.chesstier

import kotlin.random.Random
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.coach.director.TeachingMoments
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.GamePhase
import app.chesstier.game.PlayerColor
import app.chesstier.insight.InsightBuilder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class TeachEngine(vararg replies: String) : ChessEngine {
    private val q = ArrayDeque(replies.toList())
    var calls = 0
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move { calls++; return Move.fromUci(q.removeFirst())!! }
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class EngineGateTest {
    @Test
    fun gateFalseUndoesExactlyTheUserMove() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val engine = TeachEngine("d7d5", "c8g4")
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        val events = mutableListOf<String>().also { list -> loop.onEvent { list += it.kind } }
        loop.start()
        board.applyUciMove("e2e4") // gate ainda não instalado: oponente responde d5
        loop.beforeEngineReply = { false }
        board.applyUciMove("d1g4")
        assertEquals(listOf("e4", "d5"), loop.snapshot().movesSan)
        assertEquals(1, engine.calls, "o oponente não pode jogar")
        assertEquals(GamePhase.WAITING_USER, loop.phase)
        assertEquals("takeback", events.last())
        assertEquals(ChessGame.fromFen(loop.snapshot().fen).placement, board.lastPlacement.value)
    }

    @Test
    fun suspendedGateHoldsTheEngineUntilReleased() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val engine = TeachEngine("e7e5")
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.start()
        val release = CompletableDeferred<Boolean>()
        loop.beforeEngineReply = { release.await() }
        val move = async { board.applyUciMove("e2e4") }
        testScheduler.runCurrent()
        assertEquals(0, engine.calls)
        assertEquals(GamePhase.WAITING_ENGINE, loop.phase)
        release.complete(true)
        move.await()
        assertEquals(1, engine.calls)
        assertEquals(listOf("e4", "e5"), loop.snapshot().movesSan)
    }
}

class TeachingMomentsTest {
    @Test
    fun hangingQueenMomentHasThreatArrowAndExplanation() {
        val before = "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2"
        val insight = InsightBuilder.build(before, "d1g4", quality = MoveQuality.BLUNDER, refutation = listOf("c8g4", "e4d5"))
        val after = ChessGame.fromFen(before).also { it.applyMove(Move("d1", "g4")) }.fen()
        val moment = assertNotNull(TeachingMoments.build(insight, after, "Posso te mostrar uma coisa?"))
        assertEquals(BoardArrow("c8", "g4", ArrowStyle.THREAT), moment.arrows.first())
        assertEquals(ArrowStyle.IDEA, moment.arrows[1].style)
        assertTrue(moment.explanation.contains("a dama"), moment.explanation)
        // D1 (#627): a frase falada não traz casa nem lance; eles vão para o detalhe silencioso.
        val squareOrSan = Regex("""\b[a-h][1-8]\b|\b[KQRBN]?[a-h]?x?[a-h][1-8]\b""")
        assertFalse(squareOrSan.containsMatchIn(moment.explanation), moment.explanation)
        assertTrue(squareOrSan.containsMatchIn(assertNotNull(moment.detail)), "o lance vai para o detalhe: ${moment.detail}")
        assertEquals(listOf(TeachingChoice.CONTINUE, TeachingChoice.RETRY, TeachingChoice.TAKEBACK), moment.options.map { it.first })
        // #631: a chave da fala fixa é uma das que o catálogo da Sarah tem (SarahVoiceCoverageTest confere o catálogo).
        assertTrue(moment.key in TeachingMoments.KEYS, moment.key)
    }

    @Test
    fun noRefutationNoMoment() {
        val insight = InsightBuilder.build(ChessGame.STARTING_FEN, "e2e4", quality = MoveQuality.BLUNDER)
        assertNull(TeachingMoments.build(insight, ChessGame.STARTING_FEN, "?"))
    }
}

class FacadeTeachingTest {
    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    private suspend fun blunderPosition(facade: TrainingFacade) {
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4") // oponente responde d5
    }

    @Test
    fun blunderOpensMomentAndTakebackUndoesIt() = runTest {
        val engine = TeachEngine("d7d5", "c8g4")
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = MaterialAnalysisEngine())
        blunderPosition(facade)
        val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
        val moment = real { facade.teaching.first { it != null } }!!
        assertEquals("g4", moment.arrows.first().to)
        assertEquals(1, engine.calls, "o oponente espera durante o momento de ensino")
        assertEquals(moment.detail, real { facade.coachDetail.first { it != null } }, "o lance aparece no detalhe silencioso")
        facade.resolveTeaching(TeachingChoice.TAKEBACK)
        real { play.await() }
        assertEquals(listOf("e4", "d5"), facade.moves.value)
        assertNull(facade.teaching.value)
        assertEquals(1, engine.calls)
    }

    @Test
    fun continueLetsTheOpponentPunish() = runTest {
        val engine = TeachEngine("d7d5", "c8g4")
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = MaterialAnalysisEngine())
        blunderPosition(facade)
        val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
        real { facade.teaching.first { it != null } }
        facade.resolveTeaching(TeachingChoice.CONTINUE)
        real { play.await() }
        assertEquals(listOf("e4", "d5", "Qg4", "Bxg4"), facade.moves.value)
    }

    @Test
    fun neverModeSkipsTheMoment() = runTest {
        val engine = TeachEngine("d7d5", "c8g4")
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = MaterialAnalysisEngine())
        facade.setTeachMode(TeachMode.NEVER)
        blunderPosition(facade)
        real { facade.simulateUci("d1g4") }
        assertNull(facade.teaching.value)
        assertEquals(4, facade.moves.value.size)
        assertFalse(facade.coachFeed.value.any { it.startsWith("Posso te mostrar") })
    }

    @Volatile private var hang = false

    private fun facadeWith(engine: TeachEngine, writer: CoachWriter, timeoutMs: Long = 3_000L) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = MaterialAnalysisEngine(),
        writer = writer, decisionTimeoutMs = timeoutMs,
    )

    @Test
    fun questionComesFromTheDirectorDecision() = runTest {
        val basic = BasicCoachWriter()
        val writer = CoachWriter { spec, ctx -> if (spec.intent == Intent.TEACH) "Pergunta do diretor" else basic.write(spec, ctx) }
        val facade = facadeWith(TeachEngine("d7d5", "c8g4"), writer)
        blunderPosition(facade)
        val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
        val moment = real { facade.teaching.first { it != null } }!!
        assertEquals("Pergunta do diretor", moment.question)
        facade.resolveTeaching(TeachingChoice.CONTINUE)
        real { play.await() }
    }

    @Test
    fun silentDecisionGivesNoQuestionInsteadOfAStaleFeedLine() = runTest {
        val basic = BasicCoachWriter()
        val writer = CoachWriter { spec, ctx -> if (spec.intent == Intent.TEACH) null else basic.write(spec, ctx) }
        val facade = facadeWith(TeachEngine("d7d5", "c8g4"), writer)
        blunderPosition(facade)
        assertTrue(facade.coachFeed.value.any { it.isNotBlank() }, "o feed tem falas anteriores")
        val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
        val moment = real { facade.teaching.first { it != null } }!!
        assertEquals("", moment.question)
        facade.resolveTeaching(TeachingChoice.CONTINUE)
        real { play.await() }
    }

    @Test
    fun decisionTimeoutReleasesTheOpponentWithoutTeaching() = runTest {
        val basic = BasicCoachWriter()
        val writer = CoachWriter { spec, ctx -> if (hang) awaitCancellation() else basic.write(spec, ctx) }
        val facade = facadeWith(TeachEngine("d7d5", "c8g4"), writer, timeoutMs = 100)
        blunderPosition(facade)
        hang = true // the director never decides the blunder
        facade.simulateUci("d1g4") // virtual time: returns only if the gate times out and the opponent replies
        assertNull(facade.teaching.value)
        assertEquals(listOf("e4", "d5", "Qg4", "Bxg4"), facade.moves.value)
    }

    @Test
    fun blundersModeStillTeachesOnABlunder() = runTest {
        val engine = TeachEngine("d7d5", "c8g4")
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = MaterialAnalysisEngine())
        facade.setTeachMode(TeachMode.BLUNDERS)
        blunderPosition(facade)
        val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
        val moment = real { facade.teaching.first { it != null } }!!
        assertEquals("g4", moment.arrows.first().to)
        facade.resolveTeaching(TeachingChoice.TAKEBACK)
        real { play.await() }
        assertEquals(listOf("e4", "d5"), facade.moves.value)
    }

    /** Scripted analyst: after 1.e4 d5, the quiet 2.a3 costs the mover about 21 win points (a MISTAKE) and hangs nothing. */
    private val quietMistakeAnalyst = object : AnalysisEngine {
        override val name = "quiet-mistake"
        override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
            // Only the position right after 2.a3 (pawn on a3, black to move) is bad for White; the earlier plies stay even,
            // so the director's teach cooldown is not spent before the move under test.
            val afterA3 = fen.split(" ")[0].split("/")[5] == "P7" && fen.split(" ")[1] == "b"
            val line = if (afterA3) Line(Eval(cp = -250), listOf("c8g4")) else Line(Eval(cp = 0), listOf("e4d5"))
            return PositionAnalysis(fen, listOf(line), depth = 1)
        }
    }

    private suspend fun quietMistakeFacade(mode: TeachMode, engine: TeachEngine) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = quietMistakeAnalyst,
        decisionTimeoutMs = 60_000, // a missing decision would hit the 15 s guard in real() instead of passing by timeout
    ).also { it.setTeachMode(mode) }

    @Test
    fun quietMistakeOpensAMomentInAlwaysMode() = runTest {
        val facade = quietMistakeFacade(TeachMode.ALWAYS, TeachEngine("d7d5", "c8g4"))
        blunderPosition(facade)
        val play = async(Dispatchers.Default) { facade.simulateUci("a2a3") }
        real { facade.teaching.first { it != null } } // control: this setup does teach when the mode allows it
        facade.resolveTeaching(TeachingChoice.CONTINUE)
        real { play.await() }
    }

    @Test
    fun teachDowngradedByNeverModeFallsBackToExplainWhy() = runTest {
        val basic = BasicCoachWriter()
        val intents = mutableListOf<Pair<Intent, Boolean>>()
        val writer = CoachWriter { spec, ctx -> intents += spec.intent to (spec.why != null); basic.write(spec, ctx) }
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d7d5", "c8g4"), analyst = quietMistakeAnalyst,
            writer = writer, decisionTimeoutMs = 60_000,
        )
        facade.setTeachMode(TeachMode.BLUNDERS) // not a blunder: the director still picks TEACH, the facade downgrades it
        blunderPosition(facade)
        real { facade.simulateUci("a2a3") }
        assertNull(facade.teaching.value)
        assertFalse(intents.any { it.first == Intent.TEACH }, "teaching is off: $intents")
        assertTrue(intents.any { it.first == Intent.EXPLAIN_WHY && it.second }, "downgrade keeps the reason: $intents")
    }

    @Test
    fun blundersModeSkipsTheMomentForANonBlunder() = runTest {
        val engine = TeachEngine("d7d5", "c8g4")
        val facade = quietMistakeFacade(TeachMode.BLUNDERS, engine)
        blunderPosition(facade)
        real { facade.simulateUci("a2a3") }
        assertNull(facade.teaching.value)
        assertEquals(listOf("e4", "d5", "a3", "Bg4"), facade.moves.value)
        assertEquals(2, engine.calls, "o oponente respondeu sem esperar")
    }
}
