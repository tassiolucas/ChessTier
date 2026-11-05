package app.chesstier

import kotlin.random.Random
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveClassifier
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.analysis.UciInfoParser
import app.chesstier.analysis.winPercent
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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

class UciParserTest {
    @Test
    fun parsesCpMultipvAndPv() {
        val info = assertNotNull(
            UciInfoParser.parse("info depth 18 seldepth 24 multipv 2 score cp -35 nodes 1000 nps 1 pv e7e5 g1f3 b8c6", Side.WHITE),
        )
        assertEquals(2, info.multipv)
        assertEquals(18, info.depth)
        assertEquals(Eval(cp = -35), info.eval)
        assertEquals(listOf("e7e5", "g1f3", "b8c6"), info.pvUci)
        assertFalse(info.bound)
    }

    @Test
    fun scoreIsConvertedToWhitePointOfViewWhenBlackToMove() {
        val info = assertNotNull(UciInfoParser.parse("info depth 10 score cp 50 pv e7e5", Side.BLACK))
        assertEquals(Eval(cp = -50), info.eval)
        val mate = assertNotNull(UciInfoParser.parse("info depth 10 score mate -3 pv a7a6", Side.BLACK))
        assertEquals(Eval(mate = 3), mate.eval, "pretas levam mate em 3 = brancas dão mate em 3")
    }

    @Test
    fun mateForAndAgainst() {
        assertEquals(Eval(mate = 2), UciInfoParser.parse("info depth 5 score mate 2 pv d1h5", Side.WHITE)!!.eval)
        assertEquals(Eval(mate = -3), UciInfoParser.parse("info depth 5 score mate -3 pv a2a3", Side.WHITE)!!.eval)
        assertTrue(Eval(mate = 2).asCp() > Eval(mate = 5).asCp())
        assertTrue(Eval(mate = -2).asCp() < -9000)
    }

    @Test
    fun boundsAreIgnoredInCollectAndNoiseLinesSkipped() {
        assertNull(UciInfoParser.parse("info string NNUE evaluation enabled", Side.WHITE))
        assertNull(UciInfoParser.parse("info depth 3 currmove e2e4 currmovenumber 1", Side.WHITE))
        val infos = listOfNotNull(
            UciInfoParser.parse("info depth 12 multipv 1 score cp 40 pv e2e4", Side.WHITE),
            UciInfoParser.parse("info depth 13 multipv 1 score cp 90 lowerbound pv e2e4", Side.WHITE),
            UciInfoParser.parse("info depth 12 multipv 2 score cp 20 pv d2d4", Side.WHITE),
        )
        val pa = UciInfoParser.collect(ChessGame.STARTING_FEN, infos)
        assertEquals(listOf(40, 20), pa.lines.map { it.eval.cp })
        assertEquals(12, pa.depth)
    }
}

class MoveClassifierTest {
    private val classifier = MoveClassifier()
    private fun pa(fen: String, vararg lines: Pair<Int, String>) =
        PositionAnalysis(fen, lines.map { Line(Eval(cp = it.first), listOf(it.second)) }, 20)

    @Test
    fun winPercentIsSymmetric() {
        assertEquals(50.0, winPercent(0))
        assertTrue(winPercent(300) > 75)
        assertEquals(100.0, winPercent(500) + winPercent(-500), 1e-9)
    }

    @Test
    fun bestMoveIsBest() {
        val fen = ChessGame.STARTING_FEN
        val after = ChessGame.fromFen(fen).also { it.applyMove(Move("d2", "d4")) }.fen()
        val r = classifier.classify(1, fen, "d2d4", pa(fen, 30 to "d2d4", 25 to "e2e4"), pa(after, 30 to "d7d5"))
        assertEquals(MoveQuality.BEST, r.quality)
        assertEquals("d4", r.bestSan)
    }

    @Test
    fun hangingTheQueenIsABlunder() {
        val fen = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"
        val after = ChessGame.fromFen(fen).also { it.applyMove(Move("d1", "g4")) }.fen()
        val r = classifier.classify(3, fen, "d1g4", pa(fen, 40 to "g1f3"), pa(after, -850 to "d7d5"))
        assertEquals(MoveQuality.BLUNDER, r.quality)
        assertEquals("Nf3", r.bestSan)
        assertTrue(r.winPctLoss > 30)
    }

    @Test
    fun smallerLossesAreGradedAndBlackPerspectiveWorks() {
        val fen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"
        val after = ChessGame.fromFen(fen).also { it.applyMove(Move("a7", "a6")) }.fen()
        // Para as pretas: antes brancas +30, depois +160 (imprecisão) ou +320 (erro) → perda moderada.
        val inacc = classifier.classify(2, fen, "a7a6", pa(fen, 30 to "e7e5"), pa(after, 160 to "d2d4"))
        assertEquals(MoveQuality.INACCURACY, inacc.quality)
        val mistake = classifier.classify(2, fen, "a7a6", pa(fen, 30 to "e7e5"), pa(after, 320 to "d2d4"))
        assertEquals(MoveQuality.MISTAKE, mistake.quality)
        assertEquals(Side.BLACK, mistake.mover)
    }

    @Test
    fun onlyMoveWhenSecondLineCollapses() {
        // Brancas precisam recapturar; qualquer outro lance perde muito.
        val fen = "rnb1kbnr/pppp1ppp/8/4p3/4P2q/5Q2/PPPP1PPP/RNB1KBNR w KQkq - 0 3"
        val after = ChessGame.fromFen(fen).also { it.applyMove(Move("f3", "f7")) }.fen()
        val r = classifier.classify(5, fen, "f3f7", pa(fen, 50 to "f3f7", -600 to "g2g3"), pa(after, 50 to "e8d8"))
        assertEquals(MoveQuality.ONLY_MOVE, r.quality)
    }

    @Test
    fun bookMoveIsBookUnlessItLosesMuch() {
        assertTrue(OpeningBook.isBook(listOf("e2e4", "e7e5", "g1f3")))
        assertFalse(OpeningBook.isBook(listOf("e2e4", "e7e5", "d1h5")))
        val fen = ChessGame.STARTING_FEN
        val after = ChessGame.fromFen(fen).also { it.applyMove(Move("e2", "e4")) }.fen()
        val r = classifier.classify(1, fen, "e2e4", pa(fen, 30 to "d2d4"), pa(after, 28 to "e7e5"), isBook = true)
        assertEquals(MoveQuality.BOOK, r.quality)
    }

    @Test
    fun checkmateHasFullWinChance() {
        val fen = "rnbqkbnr/ppppp2p/5p2/6p1/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 3"
        val after = ChessGame.fromFen(fen).also { it.applyMove(Move("d1", "h5")) }.fen()
        val r = classifier.classify(5, fen, "d1h5", PositionAnalysis(fen, listOf(Line(Eval(mate = 1), listOf("d1h5"))), 10), PositionAnalysis(after, emptyList(), 0))
        assertEquals(MoveQuality.BEST, r.quality)
        assertTrue(r.winPctAfter > 99)
    }
}

/** Motor falso: devolve uma avaliação fixa e conta chamadas; pode ficar parado até ser liberado. */
private class CountingEngine(private val gate: CompletableDeferred<Unit>? = null) : AnalysisEngine {
    override val name = "falso"
    val calls = mutableListOf<String>()
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        calls += fen
        gate?.await()
        val first = ChessGame.fromFen(fen).legalMoves().first().uci()
        return PositionAnalysis(fen, listOf(Line(Eval(cp = 0), listOf(first))), 10)
    }
}

class AnalysisQueueTest {
    @Test
    fun cachesPositionsByFen() = runTest {
        val engine = CountingEngine()
        val queue = AnalysisQueue(engine)
        assertNotNull(queue.analyseLastMove(listOf("e2e4")))
        assertNotNull(queue.analyseLastMove(listOf("e2e4", "e7e5")))
        // start, depois de e4, depois de e5: a posição depois de e4 veio do cache.
        assertEquals(3, engine.calls.size)
        assertNotNull(queue.analyseLastMove(listOf("e2e4")))
        assertEquals(3, engine.calls.size)
    }

    @Test
    fun invalidateDiscardsPendingAnalysis() = runTest {
        val gate = CompletableDeferred<Unit>()
        val queue = AnalysisQueue(CountingEngine(gate))
        val pending = async { queue.analyseLastMove(listOf("e2e4")) }
        testScheduler.runCurrent()
        queue.invalidate() // takeback no meio da análise
        gate.complete(Unit)
        assertNull(pending.await())
        // Depois de invalidar, novas análises funcionam normalmente.
        assertNotNull(queue.analyseLastMove(listOf("d2d4")))
    }

    @Test
    fun illegalSequenceReturnsNull() = runTest {
        assertNull(AnalysisQueue(CountingEngine()).analyseLastMove(listOf("e2e5")))
    }

    @Test
    fun materialEngineSeesTheHangingQueen() = runTest {
        val queue = AnalysisQueue(MaterialAnalysisEngine())
        // 1. e4 d5 2. Qg4?? entrega a dama para o bispo de c8.
        val moves = listOf("e2e4", "d7d5", "d1g4")
        val r = assertNotNull(queue.analyseLastMove(moves))
        assertEquals(MoveQuality.BLUNDER, r.quality)
        assertEquals(3, r.before.lines.size)
        val capture = assertNotNull(queue.analyseLastMove(moves + "c8g4"))
        assertTrue(capture.quality in setOf(MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.ONLY_MOVE))
    }
}

private class ReplyEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(queue.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class FacadeAnalysisTest {
    @Test
    fun everyMoveOfTheGameGetsAnAnalysis() = runTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = ReplyEngine("e7e5", "b8c6"), analyst = CountingEngine())
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        facade.simulateUci("g1f3")
        val list = withContext(Dispatchers.Default) {
            withTimeout(10_000) { facade.analyses.first { it.size == 4 } }
        }
        assertEquals(listOf(1, 2, 3, 4), list.map { it.ply })
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6"), list.map { it.san })
        assertEquals(Side.BLACK, list[1].mover)
    }
}
