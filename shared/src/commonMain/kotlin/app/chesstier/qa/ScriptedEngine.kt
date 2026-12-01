package app.chesstier.qa

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings

/**
 * Debug `free-match?moves=` (QA): answers from a fixed game while the position is one of its positions, so an opening can be proved
 * without Maia. The wrapped [inner] engine is only started, lazily, when the game leaves the script.
 */
class ScriptedEngine(private val inner: ChessEngine, script: List<String>, startFen: String?) : ChessEngine {
    private val replies: Map<String, Move> = buildMap {
        val game = ChessGame.fromFen(startFen ?: ChessGame.STARTING_FEN)
        for (uci in script) {
            val move = Move.fromUci(uci) ?: break
            put(game.positionKey(), move)
            if (!game.applyMove(move)) break
        }
    }
    private var settings: EngineSettings? = null
    private var innerStarted = false

    override fun setStatusListener(listener: (String) -> Unit) = inner.setStatusListener(listener)
    override suspend fun start(settings: EngineSettings) { this.settings = settings }
    override suspend fun stop() { if (innerStarted) inner.stop(); innerStarted = false }
    override suspend fun bestMove(game: ChessGame): Move = replies[game.positionKey()] ?: ensureInner().bestMove(game)
    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = ensureInner().analyse(game, depth)

    private suspend fun ensureInner(): ChessEngine {
        if (!innerStarted) { inner.start(settings ?: EngineSettings()); innerStarted = true }
        return inner
    }
}
