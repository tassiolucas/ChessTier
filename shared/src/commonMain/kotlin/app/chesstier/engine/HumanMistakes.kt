package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.random.Random

/**
 * Makes the challenge opponent err like a person (#176, AC-PAR-06): it never skips a mate in 1 it can give, never
 * misses the only defence when the player threatens mate in 1, and an intentional error is mostly a plausible
 * move that does not lose material for nothing, not a random legal one.
 */
object HumanMistakes {
    /** Share of intentional errors allowed to be any (mate-safe) legal move, so the odd real blunder still happens. */
    const val CATASTROPHE_SHARE = 0.1

    /** An error may cost at most this many pawns of material compared with the best alternative to count as plausible. */
    private const val PLAUSIBLE_LOSS = 2

    fun matingMoves(game: ChessGame): List<Move> = game.legalMoves().filter { mates(game, it) }

    private fun mates(game: ChessGame, move: Move): Boolean = game.copy().let { it.applyMove(move) && it.isCheckmate() }

    fun allowsMateIn1(game: ChessGame, move: Move): Boolean =
        game.copy().let { it.applyMove(move) && matingMoves(it).isNotEmpty() }

    /** The move to play: the mate if there is one, else [wanted] (the engine move or its error), swapped for [engineMove] or a plausible defence if it allows mate in 1 and an alternative exists. */
    fun guard(game: ChessGame, wanted: Move, engineMove: Move, random: Random): Move {
        val mates = matingMoves(game)
        if (mates.isNotEmpty()) return if (engineMove in mates) engineMove else mates.random(random)
        if (!allowsMateIn1(game, wanted)) return wanted
        val safe = game.legalMoves().filter { !allowsMateIn1(game, it) }
        return when {
            safe.isEmpty() -> wanted
            engineMove in safe -> engineMove
            else -> plausible(game, safe, engineMove, random)
        }
    }

    /** An intentional error: a plausible, non-catastrophic move other than [engineMove], mate-safe whenever a safe move exists. */
    fun error(game: ChessGame, engineMove: Move, random: Random): Move {
        val legal = game.legalMoves()
        val safe = legal.filter { !allowsMateIn1(game, it) }.ifEmpty { legal }
        val others = safe.filter { it != engineMove }.ifEmpty { safe }
        if (random.nextDouble() < CATASTROPHE_SHARE) return others.random(random)
        return plausible(game, safe, engineMove, random)
    }

    private fun plausible(game: ChessGame, pool: List<Move>, engineMove: Move, random: Random): Move {
        val scored = pool.map { it to netMaterial(game, it) }
        val top = scored.maxOf { it.second }
        val fine = scored.filter { it.second >= top - PLAUSIBLE_LOSS }.map { it.first }
        return fine.filter { it != engineMove }.ifEmpty { fine }.random(random)
    }

    private val VALUE = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9, 'k' to 0)

    private fun gain(game: ChessGame, move: Move): Int {
        val target = game.pieceAt(move.to)
        val mover = game.pieceAt(move.from)?.lowercaseChar()
        val enPassant = target == null && mover == 'p' && move.from[0] != move.to[0]
        val taken = if (enPassant) 1 else target?.let { VALUE[it.lowercaseChar()] } ?: 0
        val promo = move.promotion?.let { (VALUE[it.lowercaseChar()] ?: 0) - 1 } ?: 0
        return taken + promo
    }

    /** Material the move wins, minus what the opponent wins back in one reply (counting a recapture): a 3-ply material view. */
    private fun netMaterial(game: ChessGame, move: Move): Int {
        val mine = gain(game, move)
        val after = game.copy().also { it.applyMove(move) }
        val worstReply = after.legalMoves().maxOfOrNull { reply ->
            val won = gain(after, reply)
            if (won == 0) 0 else {
                val next = after.copy().also { it.applyMove(reply) }
                won - (next.legalMoves().maxOfOrNull { gain(next, it) } ?: 0)
            }
        } ?: 0
        return mine - worstReply.coerceAtLeast(0)
    }
}
