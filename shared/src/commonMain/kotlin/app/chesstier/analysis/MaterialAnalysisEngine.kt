package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/**
 * Avaliação simples sem binário: material com busca de 1 meio-lance
 * e extensão de capturas. Basta para testes e para o simulador perceberem peça entregue.
 */
class MaterialAnalysisEngine(private val depth: Int = 1) : AnalysisEngine {
    override val name = "material"

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val game = ChessGame.fromFen(fen)
        val side = Side.ofSideToMove(game.sideToMove)
        val scored = game.legalMoves().map { move ->
            val next = game.copy().also { it.applyMove(move) }
            // negamax: valor para quem jogou = -(melhor valor do adversário)
            val (score, reply) = search(next, depth - 1)
            val positional = PositionalTiebreak.score(next, white = game.sideToMove == 'w')
            Candidate(move, -score, reply, positional)
        }.sortedWith(
            compareByDescending<Candidate> { it.score }
                .thenByDescending { it.positional }
                .thenBy { it.move.uci() },
        )
        val lines = scored.take(multiPv).map { (move, score, reply, _) ->
            Line(toEval(score).forSide(side), listOfNotNull(move.uci(), reply?.uci()))
        }
        return PositionAnalysis(fen, lines, depth)
    }

    /** Valor para quem joga em [game] e o melhor lance. */
    private fun search(game: ChessGame, plies: Int): Pair<Int, Move?> {
        val moves = game.legalMoves()
        if (moves.isEmpty()) return (if (game.inCheck()) -MATE else 0) to null
        if (plies <= 0) return quiesce(game, 3) to null
        var best = Int.MIN_VALUE
        var bestMove: Move? = null
        for (m in moves) {
            val next = game.copy().also { it.applyMove(m) }
            val v = -search(next, plies - 1).first
            if (v > best) { best = v; bestMove = m }
        }
        return best to bestMove
    }

    /** Só capturas, para não parar a conta no meio de uma troca. */
    private fun quiesce(game: ChessGame, plies: Int): Int {
        val moves = game.legalMoves()
        if (moves.isEmpty()) return if (game.inCheck()) -MATE else 0
        val stand = material(game)
        if (plies <= 0) return stand
        var best = stand
        for (m in moves) {
            if (game.pieceAt(m.to) == null) continue
            val next = game.copy().also { it.applyMove(m) }
            val v = -quiesce(next, plies - 1)
            if (v > best) best = v
        }
        return best
    }

    /** Material do ponto de vista de quem joga. */
    private fun material(game: ChessGame): Int {
        var total = 0
        for (row in game.boardMatrix()) for (cell in row) {
            if (cell.isEmpty()) continue
            val c = cell[0]
            val v = VALUES[c.lowercaseChar()] ?: 0
            total += if (c.isUpperCase()) v else -v
        }
        return if (game.sideToMove == 'w') total else -total
    }

    private data class Candidate(val move: Move, val score: Int, val reply: Move?, val positional: Int)

    private fun toEval(score: Int): Eval =
        if (kotlin.math.abs(score) >= MATE - 100) Eval(mate = if (score > 0) 1 else -1) else Eval(cp = score)

    private companion object {
        const val MATE = 100_000
        val VALUES = mapOf('p' to 100, 'n' to 300, 'b' to 320, 'r' to 500, 'q' to 900, 'k' to 0)
    }
}
