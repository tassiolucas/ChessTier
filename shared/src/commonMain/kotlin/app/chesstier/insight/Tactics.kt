package app.chesstier.insight

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.replayMoves

enum class PieceType(val letter: Char, val value: Int) {
    PAWN('p', 100), KNIGHT('n', 300), BISHOP('b', 320), ROOK('r', 500), QUEEN('q', 900), KING('k', 10_000);

    companion object {
        fun of(piece: Char): PieceType = entries.first { it.letter == piece.lowercaseChar() }
    }
}

/**
 * Tabuleiro leve para contas táticas (ataques, SEE): casa → peça (FEN: maiúscula = brancas).
 * Não valida legalidade; peças cravadas ainda "atacam" (como no SEE clássico).
 */
class TacticalBoard(private val cells: MutableMap<String, Char>) {
    constructor(game: ChessGame) : this(
        buildMap {
            for (f in 'a'..'h') for (r in 1..8) game.pieceAt("$f$r")?.let { put("$f$r", it) }
        }.toMutableMap(),
    )

    operator fun get(square: String): Char? = cells[square]
    fun copy() = TacticalBoard(cells.toMutableMap())
    fun squares(): Set<String> = cells.keys
    fun isWhite(square: String): Boolean? = cells[square]?.isUpperCase()

    /** Cópia do tabuleiro sem a peça em [square]. */
    fun without(square: String): TacticalBoard = TacticalBoard(cells.toMutableMap().also { it.remove(square) })

    fun move(from: String, to: String) {
        val p = cells.remove(from) ?: return
        cells[to] = p
    }

    /** Casas de onde peças de [white] atacam [target]. */
    fun attackersOf(target: String, white: Boolean): List<String> {
        val (tf, tr) = coords(target)
        val out = mutableListOf<String>()
        for ((sq, p) in cells) {
            if (p.isUpperCase() != white) continue
            if (attacks(sq, p, tf, tr)) out += sq
        }
        return out
    }

    /** Casas atacadas pela peça em [from]. */
    fun attacksFrom(from: String): List<String> {
        val p = cells[from] ?: return emptyList()
        val out = mutableListOf<String>()
        for (f in 0..7) for (r in 0..7) if (attacks(from, p, f, r)) out += sq(f, r)
        return out
    }

    private fun attacks(from: String, p: Char, tf: Int, tr: Int): Boolean {
        val (ff, fr) = coords(from)
        if (ff == tf && fr == tr) return false
        val df = tf - ff
        val dr = tr - fr
        return when (p.lowercaseChar()) {
            'p' -> kotlin.math.abs(df) == 1 && dr == (if (p.isUpperCase()) 1 else -1)
            'n' -> (kotlin.math.abs(df) == 1 && kotlin.math.abs(dr) == 2) || (kotlin.math.abs(df) == 2 && kotlin.math.abs(dr) == 1)
            'k' -> kotlin.math.abs(df) <= 1 && kotlin.math.abs(dr) <= 1
            'b' -> kotlin.math.abs(df) == kotlin.math.abs(dr) && clear(ff, fr, tf, tr)
            'r' -> (df == 0 || dr == 0) && clear(ff, fr, tf, tr)
            'q' -> (df == 0 || dr == 0 || kotlin.math.abs(df) == kotlin.math.abs(dr)) && clear(ff, fr, tf, tr)
            else -> false
        }
    }

    private fun clear(ff: Int, fr: Int, tf: Int, tr: Int): Boolean {
        val sf = (tf - ff).coerceIn(-1, 1)
        val sr = (tr - fr).coerceIn(-1, 1)
        var f = ff + sf
        var r = fr + sr
        while (f != tf || r != tr) {
            if (cells.containsKey(sq(f, r))) return false
            f += sf; r += sr
        }
        return true
    }

    /**
     * Peças na mesma linha a partir de [from] na direção ([df],[dr]), na ordem em que aparecem
     * (para cravada e espeto). Para na borda.
     */
    fun piecesAlong(from: String, df: Int, dr: Int): List<String> {
        val (ff, fr) = coords(from)
        val out = mutableListOf<String>()
        var f = ff + df
        var r = fr + dr
        while (f in 0..7 && r in 0..7) {
            val s = sq(f, r)
            if (cells.containsKey(s)) out += s
            f += df; r += dr
        }
        return out
    }

    companion object {
        fun coords(square: String): Pair<Int, Int> = (square[0] - 'a') to (square[1] - '1')
        fun sq(f: Int, r: Int): String = "${'a' + f}${r + 1}"
        val DIRECTIONS_DIAGONAL = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
        val DIRECTIONS_STRAIGHT = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}

fun value(piece: Char?): Int = piece?.let { PieceType.of(it).value } ?: 0

/**
 * Static exchange evaluation: saldo material (para quem faz [move]) da sequência de
 * capturas em [move].to, cada lado entrando com a peça de menor valor e podendo parar.
 * En passant e promoção são aproximados (o peão vale 100).
 */
fun see(board: TacticalBoard, move: Move): Int {
    val mover = board[move.from] ?: return 0
    val white = mover.isUpperCase()
    val b = board.copy()
    val gains = IntArray(32)
    var depth = 0
    gains[0] = value(b[move.to])
    var attackerValue = value(mover)
    b.move(move.from, move.to)
    var side = !white
    while (true) {
        val attackers = b.attackersOf(move.to, side)
        if (attackers.isEmpty()) break
        val from = attackers.minBy { value(b[it]) }
        depth++
        gains[depth] = attackerValue - gains[depth - 1]
        // O rei só captura se a casa não estiver mais defendida.
        if (b[from]?.lowercaseChar() == 'k' && b.copy().also { it.move(from, move.to) }.attackersOf(move.to, !side).isNotEmpty()) {
            depth--
            break
        }
        attackerValue = value(b[from])
        b.move(from, move.to)
        side = !side
        if (depth >= 30) break
    }
    while (depth > 0) {
        gains[depth - 1] = -maxOf(-gains[depth - 1], gains[depth])
        depth--
    }
    return gains[0]
}

fun see(game: ChessGame, move: Move): Int = see(TacticalBoard(game), move)

/** Ganho líquido mínimo (em centipeões) para chamar uma captura de "peça solta" quando ela segue outras capturas na casa. */
const val FREE_PIECE_NET = 200

/**
 * Saldo das capturas seguidas em [square] que vieram antes, do ponto de vista de quem vai capturar ali agora:
 * o que ele já levou menos o que perdeu naquela casa. [movesUci] são os lances já jogados (sem o que vai ser
 * avaliado); a cadeia termina no primeiro lance que não capturou em [square]. Sem lances válidos, 0.
 *
 * Serve para não tratar uma recaptura como peça solta: Bxg5 Cxg5 deixa o bispo "sem defesa", mas ele acabou de
 * levar um cavalo; o saldo da troca é o que importa (en passant e promoção são aproximados).
 */
fun priorExchangeBalance(movesUci: List<String>, square: String, startFen: String? = null): Int {
    val replay = replayMoves(movesUci, startFen ?: ChessGame.STARTING_FEN) ?: return 0
    var balance = 0
    var sign = -1
    for (i in movesUci.indices.reversed()) {
        if (movesUci[i].substring(2, 4) != square) break
        val taken = value(replay.history[i].pieceAt(square))
        if (taken == 0) break
        balance += sign * taken
        sign = -sign
    }
    return balance
}

/**
 * A captura de [target] ganha o bastante para ser "peça solta": o SEE leva a peça inteira e, somado ao saldo das
 * capturas anteriores na casa ([prior], de [priorExchangeBalance]), o ganho líquido passa de [FREE_PIECE_NET]
 * (ou do valor do alvo, se menor). Troca equilibrada (recaptura) não passa.
 */
fun winsPieceFree(seeGain: Int, target: Int, prior: Int): Boolean =
    seeGain >= target && seeGain + prior >= minOf(target, FREE_PIECE_NET)

/**
 * A peça em [square] está pendurada para o adversário: existe captura cujo SEE ganha
 * pelo menos o valor dela (sem defesa suficiente). Retorna o lance que a captura, ou null.
 */
fun hangingCapture(game: ChessGame, square: String): Move? {
    val target = game.pieceAt(square) ?: return null
    if (target.lowercaseChar() == 'k') return null
    val board = TacticalBoard(game)
    val attackerWhite = !target.isUpperCase()
    return board.attackersOf(square, attackerWhite)
        .map { Move(it, square, if (board[it]?.lowercaseChar() == 'p' && (square[1] == '8' || square[1] == '1')) 'q' else null) }
        // Na vez de quem captura, respeita cravadas (lance precisa ser legal).
        .filter { m -> game.sideToMove != (if (attackerWhite) 'w' else 'b') || game.isLegal(m) }
        .firstOrNull { see(board, it) >= value(target) }
}
