package app.chesstier.lessons

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-AUL-43 (#955): the 12 positions of "Como andam torre, bispo e dama" each have a clear goal (win the most valuable
 * piece the lesson piece reaches, by its own line, and keep it) and no piece without a job. Tássio, 19/12/2026, on
 * position 3 (rook f2, pawn c7 doing nothing): "Não achei esse exercício interessante. Por que o peão?"
 *
 * A piece (kings aside: the rules need them) has a job when it is the target, a capture the lesson piece could choose
 * instead, a blocker (taking it off changes where the piece can go) or bait (worth more than the target but off the
 * piece's lines, so seeing why it cannot be taken is the lesson).
 */
class PieceLinesPositionsPurposeTest {
    private val file = File("../composeApp/src/commonMain/composeResources/files/lessons/floor-01-built.tsv")
    private val value = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)

    private class Pos(val id: String, val fen: String, val solution: Move)

    private val positions: List<Pos> = file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        .filter { "pieceLines" in it[4] }.map { Pos(it[0], it[1], Move.fromUci(it[2])!!) }

    private fun squares(g: ChessGame) = ('a'..'h').flatMap { f -> (1..8).map { "$f$it" } }.filter { g.pieceAt(it) != null }

    private fun v(c: Char) = value.getValue(c.lowercaseChar())

    private fun destinations(fen: String, from: String): Set<String> =
        ChessGame.fromFen(fen).legalMoves().filter { it.from == from }.map { it.to }.toSet()

    private fun without(fen: String, square: String): String {
        val g = ChessGame.fromFen(fen)
        val rows = (8 downTo 1).joinToString("/") { r ->
            buildString {
                var empty = 0
                for (f in 'a'..'h') {
                    val p = if ("$f$r" == square) null else g.pieceAt("$f$r")
                    if (p == null) empty++ else { if (empty > 0) append(empty); empty = 0; append(p) }
                }
                if (empty > 0) append(empty)
            }
        }
        return rows + " " + fen.substringAfter(' ')
    }

    @Test fun ac_aul_43_there_are_twelve_positions_four_per_piece() {
        assertEquals(12, positions.size)
        val byPiece = positions.groupingBy { ChessGame.fromFen(it.fen).pieceAt(it.solution.from)!!.lowercaseChar() }.eachCount()
        assertEquals(mapOf('r' to 4, 'b' to 4, 'q' to 4), byPiece)
    }

    @Test fun ac_aul_43_the_goal_is_the_best_piece_the_lesson_piece_can_take_and_it_stays_safe() {
        val bad = positions.mapNotNull { p ->
            val g = ChessGame.fromFen(p.fen)
            val captures = g.legalMoves().filter { g.pieceAt(it.to) != null }.filter { g.pieceAt(it.from) == g.pieceAt(p.solution.from) }
            val target = g.pieceAt(p.solution.to)
            val best = captures.maxOf { v(g.pieceAt(it.to)!!) }
            val after = g.copy().also { it.applyMove(p.solution) }
            val recaptured = after.legalMoves().any { it.to == p.solution.to }
            when {
                target == null -> "${p.id}: the solution is not a capture"
                v(target) < 3 -> "${p.id}: the target is a pawn, not worth the lesson"
                v(target) != best || captures.count { v(g.pieceAt(it.to)!!) == best } != 1 -> "${p.id}: the best capture is not unique"
                recaptured -> "${p.id}: the piece is lost after taking"
                g.inCheck() -> "${p.id}: white starts in check"
                else -> null
            }
        }
        assertTrue(bad.isEmpty(), bad.joinToString("; "))
    }

    @Test fun ac_aul_43_no_piece_without_a_job() {
        val idle = positions.flatMap { p ->
            val g = ChessGame.fromFen(p.fen)
            val mover = p.solution.from
            val reach = destinations(p.fen, mover)
            val target = g.pieceAt(p.solution.to)!!
            squares(g).filter { it != mover && it != p.solution.to && g.pieceAt(it)!!.lowercaseChar() != 'k' }.mapNotNull { s ->
                val piece = g.pieceAt(s)!!
                val alternative = s in reach
                val blocker = destinations(without(p.fen, s), mover) != reach
                val bait = !alternative && v(piece) > v(target)
                if (alternative || blocker || bait) null else "${p.id}: $piece on $s has no job"
            }
        }
        assertTrue(idle.isEmpty(), idle.joinToString("; "))
    }
}
