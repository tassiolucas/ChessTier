package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.chess.ChessGame
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MaterialOpeningTiebreakTest {
    private val engine = MaterialAnalysisEngine()
    private val centerOrDevelopment = setOf("e2e4", "d2d4", "g1f3", "b1c3", "c2c4")

    private suspend fun bestFrom(fen: String) = engine.analyse(fen, 3, 0).best!!.pvUci.first()

    @Test
    fun firstMoveIsCenterOrDevelopmentNotRimPawn() = runTest {
        val best = bestFrom(ChessGame.STARTING_FEN)
        assertTrue(best in centerOrDevelopment, "got $best")
    }

    @Test
    fun blackReplyIsNotARimMove() = runTest {
        val fen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"
        val best = bestFrom(fen)
        assertTrue(best in setOf("e7e5", "d7d5", "g8f6", "b8c6", "c7c5", "e7e6", "c7c6", "d7d6"), "got $best")
    }

    @Test
    fun suggestionAfterFoolsMateOpeningIsNotARimPawn() = runTest {
        val fen = "rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2"
        val best = bestFrom(fen)
        assertTrue(best != "a2a3" && best != "h2h3" && best != "g2g4", "got $best")
    }

    @Test
    fun sameFenGivesSameLinesAcrossEngines() = runTest {
        val a = MaterialAnalysisEngine().analyse(ChessGame.STARTING_FEN, 5, 0)
        val b = MaterialAnalysisEngine().analyse(ChessGame.STARTING_FEN, 5, 0)
        assertEquals(a, b)
    }

    @Test
    fun positionalTiebreakDoesNotChangeEvaluation() = runTest {
        val a = engine.analyse(ChessGame.STARTING_FEN, 20, 0)
        assertTrue(a.lines.all { it.eval.cp == 0 })
    }

    @Test
    fun materialStillBeatsPositionalPreference() = runTest {
        val fen = "4k3/8/8/3q4/8/8/3Q4/4K3 w - - 0 1"
        assertEquals("d2d5", bestFrom(fen))
    }
}
