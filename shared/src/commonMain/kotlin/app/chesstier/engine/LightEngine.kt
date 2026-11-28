package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/**
 * Tiny built-in engine (#509): 2-ply alpha-beta over material. Needs no binary and no network, so a game never waits
 * for an engine net to download; it plays at a beginner level until the real engine is ready.
 */
class LightEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}

    override suspend fun stop() {}

    override suspend fun bestMove(game: ChessGame): Move {
        val moves = game.legalMoves()
        require(moves.isNotEmpty()) { "Sem lances legais" }
        var best = moves.first()
        var bestScore = Int.MIN_VALUE
        for (move in moves.sortedByDescending { captureGain(game, it) }) {
            val score = -search(game.after(move), DEPTH - 1, -MATE, MATE)
            if (score > bestScore) { bestScore = score; best = move }
        }
        return best
    }

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis =
        EngineAnalysis(scoreCp = null, pvUci = listOf(bestMove(game).uci()))

    private fun search(game: ChessGame, depth: Int, alpha: Int, beta: Int): Int {
        val moves = game.legalMoves()
        if (moves.isEmpty()) return if (game.inCheck()) -MATE + (DEPTH - depth) else 0
        if (depth == 0) return evaluate(game)
        var a = alpha
        for (move in moves.sortedByDescending { captureGain(game, it) }) {
            val score = -search(game.after(move), depth - 1, -beta, -a)
            if (score >= beta) return beta
            if (score > a) a = score
        }
        return a
    }

    private fun ChessGame.after(move: Move) = copy().also { it.applyMove(move) }

    private fun captureGain(game: ChessGame, move: Move) = game.pieceAt(move.to)?.let { value(it) } ?: 0

    /** Material from the side to move's point of view. */
    private fun evaluate(game: ChessGame): Int {
        val white = game.placement.substringBefore(' ').sumOf { c -> if (c.isUpperCase()) value(c) else -value(c) }
        return if (game.sideToMove == 'w') white else -white
    }

    private fun value(piece: Char) = when (piece.lowercaseChar()) {
        'p' -> 100; 'n' -> 320; 'b' -> 330; 'r' -> 500; 'q' -> 900; else -> 0
    }

    private companion object {
        const val DEPTH = 2
        const val MATE = 100_000
    }
}
