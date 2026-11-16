package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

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
    /** Chance of replacing the engine move by a random legal move (see [WeakeningEngine]). */
    val randomMoveRate: Double = 0.0,
)

val MAIA_BINS = listOf(1100, 1200, 1300, 1400, 1500, 1600, 1700, 1800, 1900)
const val PLAYER_ELO_MAX = 3200
const val OPPONENT_ELO_MAX = 3190
const val STOCKFISH_ELO_MIN = 1320
const val STOCKFISH_ELO_MAX = 3190

fun maiaBinFor(elo: Int): Int {
    val rounded = ((elo + 50) / 100) * 100
    return MAIA_BINS.minBy { kotlin.math.abs(it - rounded) }
}

data class OpponentSpec(
    val kind: EngineKind,
    val elo: Int,
    val maiaBin: Int,
    val skillLevel: Int,
    val caption: String,
    val randomMoveRate: Double = 0.0,
)

fun opponentFor(elo: Int): OpponentSpec {
    val target = elo.coerceIn(0, OPPONENT_ELO_MAX)
    return when {
        target in 1100..1900 -> {
            val bin = maiaBinFor(target)
            OpponentSpec(
                kind = EngineKind.HUMAN_MAIA,
                elo = bin,
                maiaBin = bin,
                skillLevel = 8,
                caption = "Maia $bin. Vale na próxima partida.",
            )
        }
        target < 1100 -> {
            val skill = ((target / 1099f) * 20).toInt().coerceIn(0, 20)
            OpponentSpec(
                kind = EngineKind.STOCKFISH,
                elo = target,
                maiaBin = 1100,
                skillLevel = skill,
                caption = "Stockfish iniciante (skill $skill). Vale na próxima partida.",
            )
        }
        else -> OpponentSpec(
            kind = EngineKind.STOCKFISH,
            elo = target.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX),
            maiaBin = 1900,
            skillLevel = 20,
            caption = "Stockfish Elo ${target.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX)}. Vale na próxima partida.",
        )
    }
}

fun opponentSettings(elo: Int): EngineSettings = settingsFor(opponentFor(elo))

fun settingsFor(spec: OpponentSpec): EngineSettings {
    return EngineSettings(
        kind = spec.kind,
        elo = spec.elo,
        skillLevel = spec.skillLevel,
        maiaRatingBin = spec.maiaBin,
        movetimeMs = if (spec.kind == EngineKind.STOCKFISH) 800 else 1,
        randomMoveRate = spec.randomMoveRate,
    )
}

data class EngineAnalysis(
    val scoreCp: Int?,
    val pvUci: List<String>,
)

interface ChessEngine {
    fun setStatusListener(listener: (String) -> Unit) {}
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
