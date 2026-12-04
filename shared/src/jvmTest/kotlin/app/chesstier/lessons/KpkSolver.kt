package app.chesstier.lessons

import app.chesstier.chess.ChessGame

/**
 * Exact king-and-pawn against king (retrograde analysis over every position, ~400k states, a second or two).
 * It is the proof behind the opposition and key-square puzzles: a move is "winning" only if the pawn side wins by force after it.
 * Squares are 0..63 (a1 = 0, h8 = 63); the pawn is always white inside, black-pawn positions are mirrored.
 */
object KpkSolver {
    private const val UNKNOWN = 0; private const val WIN = 1; private const val DRAW = 2; private const val INVALID = 3
    private fun file(s: Int) = s and 7
    private fun rank(s: Int) = s shr 3
    private fun dist(a: Int, b: Int) = maxOf(kotlin.math.abs(file(a) - file(b)), kotlin.math.abs(rank(a) - rank(b)))
    private fun idx(wk: Int, bk: Int, p: Int, white: Boolean) = (((wk * 64 + bk) * 64 + p) shl 1) or (if (white) 0 else 1)
    private val KING_STEPS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private fun kingMoves(s: Int) = KING_STEPS.mapNotNull { (a, b) -> val f = file(s) + a; val r = rank(s) + b; if (f in 0..7 && r in 0..7) r * 8 + f else null }
    private fun pawnAttacks(p: Int, s: Int) = rank(s) == rank(p) + 1 && kotlin.math.abs(file(s) - file(p)) == 1

    private val table: IntArray by lazy { solve() }

    /** Children as (new wk, new bk, new p, uci-ish tag) of a state, with the result of promotion/capture settled directly. */
    private fun valueOf(table: IntArray, wk: Int, bk: Int, p: Int, white: Boolean): Int {
        if (wk == bk || wk == p || bk == p || dist(wk, bk) <= 1) return INVALID
        if (white && pawnAttacks(p, bk)) return INVALID
        val kids = children(wk, bk, p, white)
        if (white) {
            var anyUnknown = false
            for (k in kids) { when (k) { WIN -> return WIN; UNKNOWN -> anyUnknown = true } }
            return if (anyUnknown) UNKNOWN else DRAW
        }
        if (kids.isEmpty()) return if (pawnAttacks(p, bk)) WIN else DRAW
        var anyUnknown = false
        for (k in kids) { when (k) { DRAW -> return DRAW; UNKNOWN -> anyUnknown = true } }
        return if (anyUnknown) UNKNOWN else WIN
    }

    private var current: IntArray? = null
    private fun child(wk: Int, bk: Int, p: Int, white: Boolean): Int = current!![idx(wk, bk, p, white)]

    /** Results of every legal move of the side to move (settled ones as WIN/DRAW, others looked up). */
    private fun children(wk: Int, bk: Int, p: Int, white: Boolean): List<Int> {
        val out = ArrayList<Int>()
        if (white) {
            for (n in kingMoves(wk)) if (n != p && dist(n, bk) > 1) out += child(n, bk, p, false).let { if (it == INVALID) return@let -1 else it }
            val up = p + 8
            if (up != wk && up != bk) {
                if (rank(p) == 6) out += if (dist(bk, up) > 1 || dist(wk, up) == 1) WIN else DRAW
                else out += child(wk, bk, up, false)
                if (rank(p) == 1 && up + 8 != wk && up + 8 != bk) out += child(wk, bk, up + 8, false)
            }
            return out.filter { it != -1 && it != INVALID }
        }
        for (n in kingMoves(bk)) {
            if (dist(n, wk) <= 1 || pawnAttacks(p, n)) continue
            out += if (n == p) (if (dist(wk, p) > 1) DRAW else continue) else child(wk, n, p, true)
        }
        return out.filter { it != INVALID }
    }

    private fun solve(): IntArray {
        val t = IntArray(64 * 64 * 64 * 2)
        current = t
        val pawns = (8..55).toList()
        var changed = true
        while (changed) {
            changed = false
            for (p in pawns) for (wk in 0..63) for (bk in 0..63) for (w in listOf(true, false)) {
                val i = idx(wk, bk, p, w)
                if (t[i] == WIN || t[i] == DRAW || t[i] == INVALID) continue
                val r = valueOf(t, wk, bk, p, w)
                if (r != t[i]) { t[i] = r; changed = true }
            }
        }
        for (i in t.indices) if (t[i] == UNKNOWN) t[i] = DRAW
        return t
    }

    /**
     * UCI moves that win by force for the side to move of [game] (king and pawn against king, the mover owns the pawn);
     * null when the position is not of that kind, the mover has no pawn, or it is not won.
     */
    fun winningMoves(game: ChessGame): List<String>? {
        val pieces = (0..7).flatMap { f -> (0..7).mapNotNull { r -> game.pieceAt("${'a' + f}${r + 1}")?.let { Triple(f, r, it) } } }
        val whiteMoves = game.sideToMove == 'w'
        val pawn = pieces.firstOrNull { it.third.lowercaseChar() == 'p' } ?: return null
        if (pawn.third.isUpperCase() != whiteMoves) return null
        fun s(f: Int, r: Int) = (if (whiteMoves) r else 7 - r) * 8 + f
        val mk = pieces.first { it.third.lowercaseChar() == 'k' && it.third.isUpperCase() == whiteMoves }
        val ok = pieces.first { it.third.lowercaseChar() == 'k' && it.third.isUpperCase() != whiteMoves }
        val wk = s(mk.first, mk.second); val bk = s(ok.first, ok.second); val p = s(pawn.first, pawn.second)
        if (rank(p) !in 1..6 || table[idx(wk, bk, p, true)] != WIN) return null
        val winners = game.legalMoves().filter { m ->
            val after = game.copy().also { it.applyMove(m) }
            val pieces2 = (0..7).flatMap { f -> (0..7).mapNotNull { r -> after.pieceAt("${'a' + f}${r + 1}")?.let { Triple(f, r, it) } } }
            val pw = pieces2.firstOrNull { it.third.lowercaseChar() == 'p' }
            if (m.promotion != null) return@filter m.promotion == 'q' && (dist(s(ok.first, ok.second), s(m.to[0] - 'a', m.to[1] - '1')) > 1 || dist(wk, s(m.to[0] - 'a', m.to[1] - '1')) == 1)
            if (pw == null) return@filter false
            val k1 = pieces2.first { it.third.lowercaseChar() == 'k' && it.third.isUpperCase() == whiteMoves }
            table[idx(s(k1.first, k1.second), bk, s(pw.first, pw.second), false)] == WIN
        }
        return winners.map { it.uci() }
    }
}
