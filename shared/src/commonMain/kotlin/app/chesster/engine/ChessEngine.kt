package app.chesster.engine

import app.chesster.chess.ChessGame
import app.chesster.chess.Move

enum class EngineKind {
    /** Stockfish — análise forte e linhas táticas. */
    STOCKFISH,
    /** Maia / Lc0 — estilo humano (família AlphaZero). */
    HUMAN_MAIA,
}

data class EngineSettings(
    val kind: EngineKind = EngineKind.HUMAN_MAIA,
    val elo: Int = 1500,
    val skillLevel: Int = 8,
    val maiaRatingBin: Int = 1500,
    val depth: Int? = null,
    val movetimeMs: Long = 800,
)

data class EngineAnalysis(
    val scoreCp: Int?,
    val pvUci: List<String>,
)

interface ChessEngine {
    suspend fun start(settings: EngineSettings)
    suspend fun stop()
    suspend fun bestMove(game: ChessGame): Move
    suspend fun analyse(game: ChessGame, depth: Int = 14): EngineAnalysis
}

/** Motor heurístico offline para testes/simulador sem binários nativos. */
class FallbackHumanEngine : ChessEngine {
    private var settings = EngineSettings()

    override suspend fun start(settings: EngineSettings) {
        this.settings = settings
    }

    override suspend fun stop() {}

    override suspend fun bestMove(game: ChessGame): Move {
        val moves = game.legalMoves()
        require(moves.isNotEmpty()) { "Sem lances legais" }
        val idx = (settings.maiaRatingBin / 137) % moves.size
        return moves[idx]
    }

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis =
        EngineAnalysis(scoreCp = 0, pvUci = game.legalMoves().take(1).map { it.uci() })
}

expect class NativeChessEngine() : ChessEngine {
    override suspend fun start(settings: EngineSettings)
    override suspend fun stop()
    override suspend fun bestMove(game: ChessGame): Move
    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis
}
