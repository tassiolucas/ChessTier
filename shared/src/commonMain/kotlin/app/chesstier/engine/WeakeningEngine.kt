package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.random.Random

/**
 * Decorator that makes [inner] play deliberately worse: with probability [EngineSettings.randomMoveRate]
 * the reply is a random legal move. Stockfish cannot play below ~1000 Elo on its own (Skill Level 0 and
 * UCI_Elo floor 1320), so the lowest floors need this. Analysis stays at full strength.
 */
class WeakeningEngine(
    private val inner: ChessEngine,
    private val random: Random = Random.Default,
) : ChessEngine {
    private var rate = 0.0
    private var human = false

    override fun setStatusListener(listener: (String) -> Unit) = inner.setStatusListener(listener)

    override suspend fun start(settings: EngineSettings) {
        rate = settings.randomMoveRate.coerceIn(0.0, 1.0)
        human = settings.humanErrors
        inner.start(settings)
    }

    override suspend fun stop() = inner.stop()

    override suspend fun bestMove(game: ChessGame): Move {
        val best = inner.bestMove(game)
        if (human) {
            val wanted = if (rate > 0.0 && random.nextDouble() < rate) HumanMistakes.error(game, best, random) else best
            return HumanMistakes.guard(game, wanted, best, random)
        }
        if (rate <= 0.0 || random.nextDouble() >= rate) return best
        return game.legalMoves().randomOrNull(random) ?: best
    }

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = inner.analyse(game, depth)
}
