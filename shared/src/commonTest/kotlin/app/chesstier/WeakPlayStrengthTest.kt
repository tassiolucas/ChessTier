package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.WEAK_PLAY_ELO_CEILING
import app.chesstier.engine.applyWeakPlay
import app.chesstier.engine.blunderRateFor
import app.chesstier.engine.opponentSettings
import app.chesstier.journey.Roster
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Strength proxy for the weak floors. Stockfish is not available on the JVM test classpath, so the
 * base engine plays the 2-ply best move (an optimistic stand-in for Stockfish at its weakest) and the
 * judge is a 2-ply material search. Loss per move is measured in centipawns of material.
 */
class WeakPlayStrengthTest {
    private data class Stats(val acpl: Double, val grossErrorRate: Double, val moves: Int)

    @Test
    fun sarahBandIsMappedToHeavyBlunderRate() {
        val sarah = Roster.all.first { it.id == "sarah" }
        val atMax = opponentSettings(sarah.eloMax).blunderRate
        val atMin = opponentSettings(sarah.eloMin).blunderRate
        assertEquals(0.40, atMax, 1e-9)
        assertEquals(0.60, atMin, 1e-9)
    }

    @Test
    fun blunderRateFallsMonotonicallyAndVanishesAtMaiaRange() {
        val rates = (0..WEAK_PLAY_ELO_CEILING step 50).map { blunderRateFor(it) }
        assertTrue(rates.zipWithNext().all { (a, b) -> a >= b })
        assertEquals(0.0, blunderRateFor(WEAK_PLAY_ELO_CEILING), 0.0)
        assertEquals(0.0, blunderRateFor(1500), 0.0)
    }

    @Test
    fun zeroRateKeepsEngineMoveAndFullRateStaysLegal() {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)!!
        val best = game.legalMoves().first()
        assertEquals(best, applyWeakPlay(game, best, 0.0, Random(1)))
        repeat(50) { assertTrue(game.isLegal(applyWeakPlay(game, best, 1.0, Random(it)))) }
    }

    @Test
    fun sarahPlaysFarWorseThanTheUnweakenedEngine() {
        val before = measure(blunderRate = 0.0)
        val after = measure(blunderRate = blunderRateFor(Roster.all.first { it.id == "sarah" }.eloMax))
        println("WEAKPLAY before=$before after=$after")
        assertTrue(before.moves > 100 && after.moves > 100, "too few moves measured")
        assertTrue(after.acpl in ACPL_RANGE, "ACPL ${after.acpl} outside $ACPL_RANGE")
        assertTrue(after.grossErrorRate in GROSS_RANGE, "gross ${after.grossErrorRate} outside $GROSS_RANGE")
        assertTrue(after.acpl > before.acpl + 50)
    }

    private fun measure(blunderRate: Double): Stats {
        val random = Random(SEED)
        var loss = 0.0
        var gross = 0
        var moves = 0
        repeat(GAMES) { index ->
            val game = ChessGame.fromFen(ChessGame.STARTING_FEN)!!
            val sarahIsWhite = index % 2 == 0
            var ply = 0
            while (ply < MAX_PLIES && game.legalMoves().isNotEmpty() && !game.isDrawByRule()) {
                val sarahToMove = (game.fen().split(' ')[1] == "w") == sarahIsWhite
                if (sarahToMove) {
                    val scored = game.legalMoves().map { it to judge(game, it) }
                    val best = scored.maxOf { it.second }
                    val top = scored.filter { it.second == best }.random(random).first
                    val played = applyWeakPlay(game, top, blunderRate, random)
                    val cost = (best - scored.first { it.first == played }.second).coerceAtMost(MAX_LOSS)
                    loss += cost
                    if (cost >= GROSS_CP) gross++
                    moves++
                    game.applyMove(played)
                } else {
                    game.applyMove(game.legalMoves().random(random))
                }
                ply++
            }
        }
        return Stats(loss / moves, gross.toDouble() / moves, moves)
    }


    /** 2-ply judge: material for the mover after the opponent's best reply. */
    private fun judge(game: ChessGame, move: Move): Int {
        val side = mover(game)
        val after = game.copy().also { it.applyMove(move) }
        val replies = after.legalMoves()
        if (replies.isEmpty()) return if (after.inCheck()) MATE else 0
        return replies.minOf { material(after.copy().also { g -> g.applyMove(it) }, side) }
    }

    private fun mover(game: ChessGame) = game.fen().split(' ')[1] == "w"

    private fun material(game: ChessGame, forWhite: Boolean): Int {
        var total = 0
        for (file in 'a'..'h') for (rank in '1'..'8') {
            val piece = game.pieceAt("$file$rank") ?: continue
            val value = VALUES[piece.lowercaseChar()] ?: 0
            total += if (piece.isUpperCase() == forWhite) value else -value
        }
        return total
    }

    private companion object {
        const val SEED = 179
        const val GAMES = 8
        const val MAX_PLIES = 80
        const val GROSS_CP = 300
        const val MATE = 10_000
        const val MAX_LOSS = 1_000
        val VALUES = mapOf('p' to 100, 'n' to 300, 'b' to 300, 'r' to 500, 'q' to 900)
        val ACPL_RANGE = 60.0..160.0
        val GROSS_RANGE = 0.05..0.20
    }
}
