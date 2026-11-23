package app.chesstier

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.explain.ExplanationBuilder
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.TemplateWriter
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.insight.InsightBuilder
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun analysisOf(fenBefore: String, uci: String, ply: Int = 20, quality: MoveQuality = MoveQuality.GOOD): MoveAnalysis {
    val before = ChessGame.fromFen(fenBefore)
    val move = Move.fromUci(uci)!!
    val after = before.copy().also { it.applyMove(move) }
    return MoveAnalysis(
        ply = ply, fenBefore = fenBefore, fenAfter = after.fen(), uci = uci, san = before.san(move),
        mover = Side.ofSideToMove(before.sideToMove),
        before = PositionAnalysis(fenBefore, emptyList(), 10), after = PositionAnalysis(after.fen(), emptyList<Line>(), 10),
        winPctBefore = 50.0, winPctAfter = 50.0, quality = quality, bestUci = null, bestSan = null,
    )
}

/** 1.e4 d5: o peão de e4 está atacado, então Cc3 o defende e ainda desenvolve o cavalo. */
private const val E4_ATACADO = "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2"
/** O cavalo de d1 vai a e3 e ataca a dama de f5. */
private const val DAMA_EM_F5 = "4k3/8/8/5q2/8/8/8/3NK3 w - - 0 1"
/** O cavalo de d8 (do adversário) vai a e6 e ataca a dama branca de f4. */
private const val DAMA_EM_F4 = "3nk3/8/8/8/5Q2/8/8/4K3 b - - 0 1"

class PositiveReasonsTest {
    @Test
    fun goodMoveSaysWhatItDefendsAndImproves() {
        val why = ExplanationBuilder.build(analysisOf(E4_ATACADO, "b1c3"))
        assertEquals(MoveExplanation.Defends(PieceType.KNIGHT, PieceType.PAWN, "e4"), why[0])
        assertIs<MoveExplanation.ImprovesPiece>(why[1])
        assertTrue(why.any { it is MoveExplanation.ControlsSquare }, "o cavalo também passa a controlar d5")
    }

    @Test
    fun moveThatAttacksABiggerPieceThreatensIt() {
        val why = ExplanationBuilder.build(analysisOf(DAMA_EM_F5, "d1e3")).first()
        assertEquals(MoveExplanation.Threatens(PieceType.KNIGHT, PieceType.QUEEN, "f5"), why)
    }

    @Test
    fun attackOnAnEqualDefendedPieceIsNotAThreat() {
        // O cavalo ataca um cavalo defendido por peão: não é ameaça.
        val why = ExplanationBuilder.build(analysisOf("4k3/8/2p5/3n4/8/8/8/3NK3 w - - 0 1", "d1c3"))
        assertTrue(why.none { it is MoveExplanation.Threatens }, why.toString())
    }

    @Test
    fun noInventedReasonForAPlainMove() {
        assertTrue(ExplanationBuilder.build(analysisOf("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", "a2a3")).isEmpty())
    }

    @Test
    fun weakMovesKeepTheirOwnReasonsOnly() {
        val weak = ExplanationBuilder.build(analysisOf(E4_ATACADO, "b1c3", quality = MoveQuality.BLUNDER))
        assertTrue(weak.none { it is MoveExplanation.Positive })
    }

    @Test
    fun insightCarriesTheReasonsForBothSides() {
        assertTrue(InsightBuilder.build(analysisOf(DAMA_EM_F5, "d1e3"), isPlayer = true).explanations.isNotEmpty())
        assertTrue(InsightBuilder.build(analysisOf(DAMA_EM_F4, "d8e6"), isPlayer = false).explanations.isNotEmpty())
        assertNull(InsightBuilder.build(DAMA_EM_F5, "d1e3").explanations.firstOrNull(), "sem análise não há razão")
    }
}

class ReasonsSpeechTest {
    private val bank = PhraseBank.parse(
        """{"coach":"lia","versao":1,"frases":{"EXPLAIN_WHY":{
            "PLAYER_ONE":["Esse lance {why}."],
            "PLAYER_TWO":["O lance {why}, nessa ordem."],
            "OPPONENT_ONE":["Repare: o lance dele {why}."],
            "OPPONENT_TWO":["Repare: o lance dele {why}, os dois."],
            "_":["Esse lance dá ao adversário uma resposta forte."]}}}""",
    )
    private val ctx = WriterContext("", CoachPersonas.Lia)
    private fun director() = CommentaryDirector(CoachVoice(), random = Random(3))
    private suspend fun fala(spec: UtteranceSpec) = TemplateWriter(bank, Random(1)).writeOrNull(spec, ctx)

    @Test
    fun opponentThreatBecomesASpeechWithTheThreat() = runTest {
        val insight = InsightBuilder.build(analysisOf(DAMA_EM_F4, "d8e6"), isPlayer = false)
        val spec = director().onMove(insight)!!
        assertEquals(Intent.EXPLAIN_WHY, spec.intent)
        assertIs<MoveExplanation.Threatens>(spec.why)
        assertEquals("Repare: o lance dele ameaça a dama na casa f4 e controla a casa d4, os dois.", fala(spec))
        assertEquals("Repare: o lance dele ameaça a dama na casa f4.", fala(spec.copy(extraWhy = null)))
    }

    @Test
    fun twoReasonsAreRenderedTogetherInOrderOfImportance() = runTest {
        val insight = InsightBuilder.build(analysisOf(E4_ATACADO, "b1c3"), isPlayer = true)
        val spec = director().onMove(insight)!!
        assertEquals(Intent.EXPLAIN_WHY, spec.intent)
        assertEquals("O lance defende o peão na casa e4 e põe o cavalo em jogo, nessa ordem.", fala(spec))
    }

    @Test
    fun oneReasonUsesTheSingleReasonKey() = runTest {
        val insight = InsightBuilder.build(analysisOf(DAMA_EM_F5, "d1e3"), isPlayer = true)
        val spec = director().onMove(insight)!!.copy(extraWhy = null)
        assertEquals("Esse lance ameaça a dama na casa f5.", fala(spec))
    }

    @Test
    fun theFallbackWriterNeverClaimsAReplyThatDoesNotExist() = runTest {
        val insight = InsightBuilder.build(analysisOf(E4_ATACADO, "b1c3"), isPlayer = true)
        val spec = director().onMove(insight)!!
        val text = BasicCoachWriter().write(spec, ctx)!!
        assertEquals("Esse lance defende o peão na casa e4 e põe o cavalo em jogo.", text)
    }
}

/** Critério herdado da #61: numa partida longa nenhuma fala de lance fica só no "de X para Y" quando há razão. */
class LongGameCoverageTest {
    private val game = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d4 e5d4 c3d4 c5b4 b1c3 f6e4 e1g1 e4c3 b2c3 b4c3 c1a3 d7d6"
        .split(" ")

    @Test
    fun everySpokenMoveWithAReasonSaysIt() = runTest {
        val director = CommentaryDirector(CoachVoice(), random = Random(5))
        val replay = ChessGame()
        var withReason = 0
        var spokenWithReason = 0
        for ((index, uci) in game.withIndex()) {
            val analysis = analysisOf(replay.fen(), uci, ply = index + 1)
            replay.applyMove(Move.fromUci(uci)!!)
            val insight = InsightBuilder.build(analysis, isPlayer = index % 2 == 0)
            val hasReason = insight.explanations.any { it is MoveExplanation.Positive }
            val spec = director.onMove(insight)
            if (hasReason) withReason++
            if (spec == null || !hasReason) continue
            if (spec.intent in setOf(Intent.EXPLAIN_CONCEPT, Intent.OPPONENT_INTENT)) {
                error("lance ${insight.san} (${spec.intent}) fala só o conceito havendo razão: ${insight.explanations}")
            }
            if (spec.intent == Intent.EXPLAIN_WHY) {
                spokenWithReason++
                val text = BasicCoachWriter().write(spec, WriterContext("", CoachPersonas.Lia))!!
                assertTrue(!Regex("""\bpara [a-h][1-8]\b""").containsMatchIn(text), text)
                assertTrue(" e " in text || text.startsWith("Esse lance "), text)
            }
        }
        assertTrue(withReason >= 8, "a partida tem de oferecer razões: $withReason")
        assertTrue(spokenWithReason >= 3, "e o diretor tem de usá-las: $spokenWithReason")
    }
}

private class WhyScriptEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(queue.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class TeachingMomentReasonTest {
    @Test
    fun theMomentExplainsWhatTheBestMoveDid() = runTest {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = WhyScriptEngine("d7d5", "c8g4"), analyst = MaterialAnalysisEngine(),
        )
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        val play = async(Dispatchers.Default) { facade.simulateUci("d1g4") }
        val moment = withContext(Dispatchers.Default) { withTimeout(15_000) { facade.teaching.first { it != null } } }!!
        assertTrue("O melhor era" in moment.explanation, moment.explanation)
        facade.resolveTeaching(TeachingChoice.CONTINUE)
        withContext(Dispatchers.Default) { withTimeout(15_000) { play.await() } }
    }
}
