package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.review.ReviewAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Motor de análise que nunca responde, como "A rede stockfish/... ainda não foi baixada" (QA do #834). */
private class UnavailableAnalyst : AnalysisEngine {
    override val name = "indisponivel"
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis =
        error("A rede stockfish/nn-b1a57edbea57 ainda não foi baixada.")
}

private class MaterEngine : ChessEngine {
    private val q = ArrayDeque(listOf("e7e5", "d8h4"))
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** AC-REV-12 (#834): sem análise do motor, a revisão diz que a análise não está disponível; nunca "partida limpa". */
class ReviewWithoutAnalysisTest {
    @Test
    fun AC_REV_12_engineUnavailableGameIsNotClean() = runTest {
        withContext(Dispatchers.Default) {
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = MaterEngine(), analyst = UnavailableAnalyst())
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("f2f3")
            facade.simulateUci("g2g4") // ...Qh4#, partida acabou sem nenhuma análise
            val record = facade.recentGames.value.first()
            assertEquals(ReviewAvailability.UNAVAILABLE, facade.reviewAvailability(record))
            assertEquals(ReviewAvailability.UNAVAILABLE, facade.reviewAvailability())
            assertNotEquals(ReviewAvailability.CLEAN, facade.reviewAvailability(record))
        }
    }

    @Test
    fun AC_REV_12_analysedGameWithNothingToReviewStaysClean() {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        val clean = app.chesstier.data.GameRecord(id = "x", pgn = "1. e4 e5", keyMoments = emptyList(), analysisAvailable = true)
        assertEquals(ReviewAvailability.CLEAN, facade.reviewAvailability(clean))
        assertEquals(ReviewAvailability.UNAVAILABLE, facade.reviewAvailability(clean.copy(analysisAvailable = false)))
    }

    @Test
    fun AC_REV_12_retryWithEngineBackAnalysesAndOpensTheReview() = runTest {
        withContext(Dispatchers.Default) {
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), analyst = app.chesstier.analysis.MaterialAnalysisEngine())
            val record = app.chesstier.data.GameRecord(
                id = "q", pgn = "1. e4 f6 2. d4 g5 3. Qh5#", userColor = "white", result = "1-0", analysisAvailable = false,
            )
            assertEquals(ReviewAvailability.UNAVAILABLE, facade.reviewAvailability(record))
            assertEquals(ReviewAvailability.MOMENTS, facade.retryReviewAnalysis(record))
            assertEquals(ReviewAvailability.MOMENTS, facade.reviewAvailability(record))
            assertEquals(true, facade.openReview(record))
            // Motor ainda fora do ar: segue indisponível, não vira "limpa".
            val down = TrainingFacade(random = Random(1), board = MockChessnutBoard(), analyst = UnavailableAnalyst())
            assertEquals(ReviewAvailability.UNAVAILABLE, down.retryReviewAnalysis(record))
        }
    }
}
