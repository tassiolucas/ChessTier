package app.chesstier.chess

/**
 * Núcleo de xadrez em Kotlin puro (commonMain) para iOS/Android.
 *
 * Representação interna: 64 casas, índice = linha * 8 + coluna, linha 0 = 8ª fileira
 * (mesma ordem do placement FEN), coluna 0 = coluna "a". Casa vazia = ' '.
 */

data class Move(val from: String, val to: String, val promotion: Char? = null) {
    fun uci(): String = buildString {
        append(from)
        append(to)
        promotion?.let { append(it.lowercaseChar()) }
    }

    companion object {
        fun fromUci(uci: String): Move? {
            if (uci.length !in 4..5) return null
            val from = uci.substring(0, 2)
            val to = uci.substring(2, 4)
            if (!isSquare(from) || !isSquare(to)) return null
            val promo = if (uci.length == 5) uci[4].lowercaseChar() else null
            if (promo != null && promo !in "qrbn") return null
            return Move(from, to, promo)
        }
    }
}

/**
 * Contador de trabalho do núcleo, para testes de desempenho que não dependem da carga da máquina (#726).
 * Só soma; quem mede lê a diferença antes/depois. Não é thread-safe de propósito (é diagnóstico).
 */
internal object EngineWork {
    /** Quantas vezes um lance pseudo-legal foi testado (cópia do tabuleiro + aplicação + xeque): o custo dominante. */
    var legalityChecks: Long = 0
}

class ChessGame private constructor(private val board: CharArray) {
    constructor(initialPlacement: String = STARTING_PLACEMENT) : this(parsePlacement(initialPlacement))

    val placement: String get() = boardToPlacement(board)
    var sideToMove: Char = 'w'
        internal set
    var fullmoveNumber: Int = 1
        internal set
    var halfmoveClock: Int = 0
        internal set
    var castling: String = "KQkq"
        internal set
    var enPassant: String = "-"
        internal set

    fun fen(): String =
        "$placement $sideToMove $castling $enPassant $halfmoveClock $fullmoveNumber"

    /** Chave para repetição de posição (sem relógios). */
    fun positionKey(): String = "$placement $sideToMove $castling ${effectiveEnPassant()}"

    fun boardMatrix(): List<List<String>> =
        List(8) { r -> List(8) { f -> board[r * 8 + f].let { if (it == EMPTY) "" else it.toString() } } }

    fun pieceAt(square: String): Char? = board[squareIndex(square)].takeIf { it != EMPTY }

    fun copy(): ChessGame {
        val g = ChessGame(board.copyOf())
        g.sideToMove = sideToMove
        g.fullmoveNumber = fullmoveNumber
        g.halfmoveClock = halfmoveClock
        g.castling = castling
        g.enPassant = enPassant
        return g
    }

    fun legalMoves(): List<Move> {
        val white = sideToMove == 'w'
        val pseudo = ArrayList<Move>(48)
        for (i in 0 until 64) {
            val p = board[i]
            if (p == EMPTY || p.isUpperCase() != white) continue
            generatePseudo(i, p, pseudo)
        }
        return pseudo.filter { wouldBeLegal(it) }
    }

    /** Pieces the pawn may become on from->to (queen, rook, bishop, knight); empty when the move is no promotion. */
    fun promotionChoices(from: String, to: String): List<Char> =
        legalMoves().filter { it.from == from && it.to == to }.mapNotNull { it.promotion }

    fun isLegal(move: Move): Boolean {
        val normalized = normalizePromotion(move) ?: return false
        return legalMoves().any { it == normalized }
    }

    /** Aplica o lance se for legal. Retorna false (sem alterar nada) se for ilegal. */
    fun applyMove(move: Move): Boolean {
        val normalized = normalizePromotion(move) ?: return false
        if (legalMoves().none { it == normalized }) return false
        applyUnchecked(normalized)
        return true
    }

    /** Placement resultante de um lance legal, sem alterar este jogo. */
    fun placementAfter(move: Move): String = copy().also { it.applyUnchecked(move) }.placement

    fun isCheckmate(): Boolean = inCheck() && legalMoves().isEmpty()
    fun isStalemate(): Boolean = !inCheck() && legalMoves().isEmpty()
    fun isDrawByRule(): Boolean = halfmoveClock >= 100 || isInsufficientMaterial()
    fun inCheck(): Boolean = isKingAttacked(sideToMove == 'w')

    /** Rei contra rei, rei + peça menor contra rei, ou só bispos da mesma cor. */
    fun isInsufficientMaterial(): Boolean {
        val minors = mutableListOf<Pair<Char, Int>>()
        for (i in 0 until 64) {
            val p = board[i]
            if (p == EMPTY) continue
            when (p.lowercaseChar()) {
                'k' -> {}
                'b', 'n' -> minors += p to i
                else -> return false
            }
        }
        if (minors.size <= 1) return true
        if (minors.all { it.first.lowercaseChar() == 'b' }) {
            val colors = minors.map { (it.second / 8 + it.second % 8) % 2 }.toSet()
            return colors.size == 1
        }
        return false
    }

    /**
     * O lado [white] tem material para dar mate (no mínimo com ajuda do adversário)?
     * Só rei, ou rei + uma peça menor, não tem; qualquer peão/torre/dama ou duas menores tem.
     */
    fun hasMatingMaterial(white: Boolean): Boolean {
        var minors = 0
        for (p in board) {
            if (p == EMPTY || p.isUpperCase() != white) continue
            when (p.lowercaseChar()) {
                'k' -> {}
                'b', 'n' -> minors++
                else -> return true
            }
        }
        return minors >= 2
    }

    /** Notação algébrica padrão (SAN) de um lance legal nesta posição. */
    fun san(move: Move): String {
        val after = copy().also { it.applyUnchecked(move) }
        val suffix = when {
            after.isCheckmate() -> "#"
            after.inCheck() -> "+"
            else -> ""
        }
        return sanWithoutSuffix(move, legalMoves()) + suffix
    }

    /** SAN sem o "+"/"#": não precisa testar xeque-mate, que é o custo de [san]. [legal] são os lances legais de agora (a desambiguação olha os rivais). */
    private fun sanWithoutSuffix(move: Move, legal: List<Move>): String {
        val from = squareIndex(move.from)
        val to = squareIndex(move.to)
        val piece = board[from]
        val kind = piece.lowercaseChar()
        val base = when {
            kind == 'k' && kotlin.math.abs(from % 8 - to % 8) == 2 ->
                if (to % 8 == 6) "O-O" else "O-O-O"
            kind == 'p' -> buildString {
                val capture = from % 8 != to % 8
                if (capture) append(move.from[0]).append('x')
                append(move.to)
                move.promotion?.let { append('=').append(it.uppercaseChar()) }
            }
            else -> buildString {
                append(kind.uppercaseChar())
                val rivals = legal.filter {
                    it.to == move.to && it.from != move.from && board[squareIndex(it.from)] == piece
                }
                if (rivals.isNotEmpty()) {
                    val sameFile = rivals.any { it.from[0] == move.from[0] }
                    val sameRank = rivals.any { it.from[1] == move.from[1] }
                    when {
                        !sameFile -> append(move.from[0])
                        !sameRank -> append(move.from[1])
                        else -> append(move.from)
                    }
                }
                if (board[to] != EMPTY) append('x')
                append(move.to)
            }
        }
        return base
    }

    /** Converte SAN ("Nf3", "exd5", "O-O", "e8=Q+") ou UCI em lance legal. */
    fun parseMove(text: String): Move? {
        val clean = text.trim().trimEnd('+', '#', '!', '?').replace("0-0-0", "O-O-O").replace("0-0", "O-O")
        if (clean.isEmpty()) return null
        val legal = legalMoves()
        Move.fromUci(clean)?.let { uci -> legal.firstOrNull { it == uci }?.let { return it } }
        return legal.firstOrNull { sanWithoutSuffix(it, legal) == clean }
    }

    // ---------------------------------------------------------------- internos

    private fun normalizePromotion(move: Move): Move? {
        val from = indexOfOrNull(move.from) ?: return null
        indexOfOrNull(move.to) ?: return null
        val p = board[from]
        val reachesLastRank = p.lowercaseChar() == 'p' && (move.to[1] == '8' || move.to[1] == '1')
        val promo = move.promotion?.lowercaseChar()
        return when {
            reachesLastRank && promo == null -> null
            reachesLastRank -> move.copy(promotion = promo)
            promo != null -> null
            else -> move
        }
    }

    private fun effectiveEnPassant(): String {
        if (enPassant == "-") return "-"
        val target = indexOfOrNull(enPassant) ?: return "-"
        val white = sideToMove == 'w'
        val pawn = if (white) 'P' else 'p'
        val fromRow = target / 8 + if (white) 1 else -1
        val canCapture = listOf(-1, 1).any { df ->
            val f = target % 8 + df
            f in 0..7 && fromRow in 0..7 && board[fromRow * 8 + f] == pawn &&
                wouldBeLegal(Move(squareName(fromRow * 8 + f), enPassant))
        }
        return if (canCapture) enPassant else "-"
    }

    private fun wouldBeLegal(move: Move): Boolean {
        EngineWork.legalityChecks++
        val copy = copy()
        val moverWhite = sideToMove == 'w'
        copy.applyUnchecked(move)
        return !copy.isKingAttacked(moverWhite)
    }

    internal fun applyUnchecked(move: Move) {
        val from = squareIndex(move.from)
        val to = squareIndex(move.to)
        val piece = board[from]
        val captured = board[to]
        val white = piece.isUpperCase()
        val kind = piece.lowercaseChar()
        var isCapture = captured != EMPTY

        board[to] = piece
        board[from] = EMPTY

        if (kind == 'k' && kotlin.math.abs(from % 8 - to % 8) == 2) {
            val row = from / 8
            val kingSide = to % 8 > from % 8
            val rookFrom = row * 8 + if (kingSide) 7 else 0
            val rookTo = row * 8 + if (kingSide) 5 else 3
            board[rookTo] = board[rookFrom]
            board[rookFrom] = EMPTY
        }

        if (kind == 'p' && from % 8 != to % 8 && captured == EMPTY) {
            board[(from / 8) * 8 + to % 8] = EMPTY
            isCapture = true
        }

        move.promotion?.let { board[to] = if (white) it.uppercaseChar() else it.lowercaseChar() }

        var rights = castling
        fun drop(c: Char) { rights = rights.replace(c.toString(), "") }
        if (kind == 'k') {
            if (white) { drop('K'); drop('Q') } else { drop('k'); drop('q') }
        }
        for (sq in listOf(from, to)) {
            when (sq) {
                63 -> drop('K') // h1
                56 -> drop('Q') // a1
                7 -> drop('k')  // h8
                0 -> drop('q')  // a8
            }
        }
        castling = rights.ifEmpty { "-" }

        enPassant = if (kind == 'p' && kotlin.math.abs(from / 8 - to / 8) == 2) {
            squareName(((from / 8 + to / 8) / 2) * 8 + from % 8)
        } else {
            "-"
        }
        halfmoveClock = if (kind == 'p' || isCapture) 0 else halfmoveClock + 1
        if (!white) fullmoveNumber++
        sideToMove = if (white) 'b' else 'w'
    }

    private fun generatePseudo(i: Int, p: Char, out: MutableList<Move>) {
        val white = p.isUpperCase()
        val r = i / 8
        val f = i % 8
        val from = squareName(i)
        when (p.lowercaseChar()) {
            'p' -> {
                val dir = if (white) -1 else 1
                val startRow = if (white) 6 else 1
                val promoRow = if (white) 0 else 7
                val nr = r + dir
                fun add(target: Int) {
                    if (target / 8 == promoRow) {
                        for (pr in PROMOTIONS) out += Move(from, squareName(target), pr)
                    } else {
                        out += Move(from, squareName(target))
                    }
                }
                if (nr in 0..7 && board[nr * 8 + f] == EMPTY) {
                    add(nr * 8 + f)
                    val nr2 = r + 2 * dir
                    if (r == startRow && board[nr2 * 8 + f] == EMPTY) out += Move(from, squareName(nr2 * 8 + f))
                }
                for (df in intArrayOf(-1, 1)) {
                    val nf = f + df
                    if (nf !in 0..7 || nr !in 0..7) continue
                    val t = nr * 8 + nf
                    val target = board[t]
                    if (target != EMPTY && target.isUpperCase() != white) add(t)
                    else if (target == EMPTY && enPassant == squareName(t)) out += Move(from, squareName(t))
                }
            }
            'n' -> for ((dr, df) in KNIGHT) addStep(r + dr, f + df, white, from, out)
            'b' -> slide(r, f, white, from, DIAGONALS, out)
            'r' -> slide(r, f, white, from, ORTHOGONALS, out)
            'q' -> { slide(r, f, white, from, DIAGONALS, out); slide(r, f, white, from, ORTHOGONALS, out) }
            'k' -> {
                for ((dr, df) in KING) addStep(r + dr, f + df, white, from, out)
                generateCastling(i, white, out)
            }
        }
    }

    private fun generateCastling(i: Int, white: Boolean, out: MutableList<Move>) {
        val row = if (white) 7 else 0
        if (i != row * 8 + 4) return
        val enemyWhite = !white
        if (isAttacked(i, enemyWhite)) return
        val kingRight = if (white) 'K' else 'k'
        val queenRight = if (white) 'Q' else 'q'
        val rook = if (white) 'R' else 'r'
        val b = row * 8
        if (kingRight in castling && board[b + 7] == rook && board[b + 5] == EMPTY && board[b + 6] == EMPTY &&
            !isAttacked(b + 5, enemyWhite) && !isAttacked(b + 6, enemyWhite)
        ) {
            out += Move(squareName(i), squareName(b + 6))
        }
        if (queenRight in castling && board[b] == rook && board[b + 1] == EMPTY && board[b + 2] == EMPTY &&
            board[b + 3] == EMPTY && !isAttacked(b + 3, enemyWhite) && !isAttacked(b + 2, enemyWhite)
        ) {
            out += Move(squareName(i), squareName(b + 2))
        }
    }

    private fun addStep(r: Int, f: Int, white: Boolean, from: String, out: MutableList<Move>) {
        if (r !in 0..7 || f !in 0..7) return
        val t = board[r * 8 + f]
        if (t == EMPTY || t.isUpperCase() != white) out += Move(from, squareName(r * 8 + f))
    }

    private fun slide(r: Int, f: Int, white: Boolean, from: String, dirs: Array<IntArray>, out: MutableList<Move>) {
        for (d in dirs) {
            var nr = r + d[0]
            var nf = f + d[1]
            while (nr in 0..7 && nf in 0..7) {
                val t = board[nr * 8 + nf]
                if (t == EMPTY) {
                    out += Move(from, squareName(nr * 8 + nf))
                } else {
                    if (t.isUpperCase() != white) out += Move(from, squareName(nr * 8 + nf))
                    break
                }
                nr += d[0]
                nf += d[1]
            }
        }
    }

    private fun isKingAttacked(white: Boolean): Boolean {
        val king = if (white) 'K' else 'k'
        val idx = board.indexOf(king)
        if (idx < 0) return false
        return isAttacked(idx, !white)
    }

    /** A casa é atacada por alguma peça do lado [byWhite]? (sem gerar lances) */
    private fun isAttacked(square: Int, byWhite: Boolean): Boolean {
        val r = square / 8
        val f = square % 8
        fun at(rr: Int, ff: Int): Char = if (rr in 0..7 && ff in 0..7) board[rr * 8 + ff] else EMPTY
        fun mine(c: Char, kind: Char) = c != EMPTY && c.isUpperCase() == byWhite && c.lowercaseChar() == kind

        val pawnRow = if (byWhite) r + 1 else r - 1
        if (mine(at(pawnRow, f - 1), 'p') || mine(at(pawnRow, f + 1), 'p')) return true
        for ((dr, df) in KNIGHT) if (mine(at(r + dr, f + df), 'n')) return true
        for ((dr, df) in KING) if (mine(at(r + dr, f + df), 'k')) return true
        for (d in DIAGONALS) if (rayHits(r, f, d, byWhite, 'b')) return true
        for (d in ORTHOGONALS) if (rayHits(r, f, d, byWhite, 'r')) return true
        return false
    }

    private fun rayHits(r: Int, f: Int, d: IntArray, byWhite: Boolean, slider: Char): Boolean {
        var nr = r + d[0]
        var nf = f + d[1]
        while (nr in 0..7 && nf in 0..7) {
            val c = board[nr * 8 + nf]
            if (c != EMPTY) {
                if (c.isUpperCase() != byWhite) return false
                val k = c.lowercaseChar()
                return k == slider || k == 'q'
            }
            nr += d[0]
            nf += d[1]
        }
        return false
    }

    companion object {
        const val STARTING_PLACEMENT = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
        const val STARTING_FEN = "$STARTING_PLACEMENT w KQkq - 0 1"

        private const val EMPTY = ' '
        private val PROMOTIONS = charArrayOf('q', 'r', 'b', 'n')
        private val KNIGHT = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        private val KING = listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)
        private val DIAGONALS = arrayOf(intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1))
        private val ORTHOGONALS = arrayOf(intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1))

        fun fromFen(fen: String): ChessGame {
            val parts = fen.trim().split(Regex("\\s+"))
            val g = ChessGame(parts[0])
            if (parts.size > 1 && parts[1].isNotEmpty()) g.sideToMove = parts[1][0]
            if (parts.size > 2) g.castling = parts[2]
            if (parts.size > 3) g.enPassant = parts[3]
            if (parts.size > 4) g.halfmoveClock = parts[4].toIntOrNull() ?: 0
            if (parts.size > 5) g.fullmoveNumber = parts[5].toIntOrNull() ?: 1
            return g
        }

        /** Único lance legal que leva [before] exatamente a [newPlacement], se existir. */
        fun inferMoveFromPlacements(before: ChessGame, newPlacement: String): Move? {
            if (before.placement == newPlacement) return null
            return before.legalMoves().firstOrNull { before.placementAfter(it) == newPlacement }
        }

        private fun indexOfOrNull(square: String): Int? {
            if (!isSquare(square)) return null
            return (8 - square[1].digitToInt()) * 8 + (square[0] - 'a')
        }

        private fun squareIndex(square: String): Int =
            indexOfOrNull(square) ?: throw IllegalArgumentException("Casa inválida: $square")

        private fun squareName(i: Int): String = "${'a' + i % 8}${8 - i / 8}"

        private fun parsePlacement(placement: String): CharArray {
            val rows = placement.split('/')
            require(rows.size == 8) { "Placement FEN inválido: $placement" }
            val out = CharArray(64) { EMPTY }
            for ((r, row) in rows.withIndex()) {
                var f = 0
                for (ch in row) {
                    if (ch.isDigit()) {
                        f += ch.digitToInt()
                    } else {
                        require(ch.lowercaseChar() in "pnbrqk") { "Peça inválida: $ch" }
                        require(f < 8) { "Linha FEN longa demais: $row" }
                        out[r * 8 + f] = ch
                        f++
                    }
                }
                require(f == 8) { "Linha FEN com $f casas: $row" }
            }
            return out
        }

        private fun boardToPlacement(board: CharArray): String = buildString {
            for (r in 0 until 8) {
                if (r > 0) append('/')
                var empty = 0
                for (f in 0 until 8) {
                    val c = board[r * 8 + f]
                    if (c == EMPTY) {
                        empty++
                    } else {
                        if (empty > 0) { append(empty); empty = 0 }
                        append(c)
                    }
                }
                if (empty > 0) append(empty)
            }
        }
    }
}

private fun isSquare(s: String): Boolean = s.length == 2 && s[0] in 'a'..'h' && s[1] in '1'..'8'

/** Uma lista de lances reproduzida: a posição final, as posições anteriores (uma por lance) e o SAN de cada lance. */
class Replay(val game: ChessGame, val history: List<ChessGame>, val san: List<String>)

/** Instrumento de teste (AC-TRE-35): quantas vezes [replayMoves] rodou. Os testes contam trabalho com ele, nunca relógio. */
internal var replayMovesCalls: Long = 0

/**
 * Reproduz [movesUci] a partir de [startFen]. null se o FEN for inválido ou algum lance for ilegal:
 * é o único lugar que repete lances (sessão salva, retomada no GameLoop e fila de análise).
 */
fun replayMoves(movesUci: List<String>, startFen: String = ChessGame.STARTING_FEN): Replay? {
    replayMovesCalls++
    val game = runCatching { ChessGame.fromFen(startFen) }.getOrNull() ?: return null
    val history = mutableListOf<ChessGame>()
    val san = mutableListOf<String>()
    for (uci in movesUci) {
        val move = Move.fromUci(uci) ?: return null
        if (!game.isLegal(move)) return null
        history += game.copy()
        san += game.san(move)
        game.applyMove(move)
    }
    return Replay(game, history, san)
}

enum class BoardOrientation { Normal, Rotated }

fun rotateSquare180(square: String): String {
    val file = 'a' + ('h'.code - square[0].code)
    val rank = '1' + ('8'.code - square[1].code)
    return "$file$rank"
}

fun rotatePlacement180(placement: String): String {
    val rotated = fenPlacementToMatrix(placement).reversed().map { it.reversed() }
    return matrixToPlacement(rotated)
}

fun detectStartingOrientation(placement: String): BoardOrientation? = when (placement) {
    ChessGame.STARTING_PLACEMENT -> BoardOrientation.Normal
    rotatePlacement180(ChessGame.STARTING_PLACEMENT) -> BoardOrientation.Rotated
    else -> null
}

/** Exatamente uma peça foi levantada e nada mais mudou. */
fun isPieceInHand(before: String, after: String): Boolean {
    val diff = placementDiff(before, after) ?: return false
    return diff.size == 1 && diff.single().after == ""
}

/**
 * [current] é um estado intermediário a caminho de [target], partindo de [before]?
 * Toda casa que mudou precisa ser uma casa que o lance completo também muda, e estar
 * vazia (peça levantada) ou já com a peça final. Cobre capturas, roque e en passant
 * feitos em etapas no tabuleiro físico.
 */
fun isPartialTransition(before: String, current: String, target: String): Boolean {
    if (current == target) return false
    val b = fenPlacementToMatrix(before)
    val c = fenPlacementToMatrix(current)
    val t = fenPlacementToMatrix(target)
    if (!validMatrix(b) || !validMatrix(c) || !validMatrix(t)) return false
    for (r in 0 until 8) {
        for (f in 0 until 8) {
            val now = c[r][f]
            if (now == b[r][f]) continue
            if (t[r][f] == b[r][f]) return false
            if (now != "" && now != t[r][f]) return false
        }
    }
    return true
}

/** Só peças foram levantadas (nenhuma colocada ou trocada). */
fun isOnlyLifted(before: String, current: String): Boolean {
    val diff = placementDiff(before, current) ?: return false
    return diff.isNotEmpty() && diff.all { it.after == "" }
}

/** Uma casa que mudou: a peça antes e depois ("" = vazia). */
private data class SquareChange(val square: String, val before: String, val after: String)

private fun placementDiff(before: String, after: String): List<SquareChange>? {
    val previous = fenPlacementToMatrix(before)
    val current = fenPlacementToMatrix(after)
    if (!validMatrix(previous) || !validMatrix(current)) return null
    val out = mutableListOf<SquareChange>()
    for (r in 0 until 8) for (f in 0 until 8) {
        if (previous[r][f] != current[r][f]) out += SquareChange("${'a' + f}${8 - r}", previous[r][f], current[r][f])
    }
    return out
}

/** Casas em que [current] difere de [target] (peça faltando, sobrando ou trocada); null se alguma posição for inválida. */
fun differingSquares(current: String, target: String): Set<String>? =
    placementDiff(current, target)?.mapTo(mutableSetOf()) { it.square }

/**
 * A posição inicial que o jogador está montando: normal (brancas na fileira 1) ou girada (pretas na fileira 1),
 * a que estiver mais perto de [current]. Empate fica com a normal.
 */
fun nearestStartingPlacement(current: String): String {
    val normal = ChessGame.STARTING_PLACEMENT
    val rotated = rotatePlacement180(normal)
    val toNormal = differingSquares(current, normal)?.size ?: Int.MAX_VALUE
    val toRotated = differingSquares(current, rotated)?.size ?: Int.MAX_VALUE
    return if (toRotated < toNormal) rotated else normal
}

private fun validMatrix(m: List<List<String>>) = m.size == 8 && m.all { it.size == 8 }

internal fun fenPlacementToMatrix(placement: String): List<List<String>> =
    placement.split("/").map { row ->
        buildList {
            for (ch in row) {
                if (ch.isDigit()) repeat(ch.digitToInt()) { add("") }
                else add(ch.toString())
            }
        }
    }

internal fun matrixToPlacement(matrix: List<List<String>>): String =
    matrix.joinToString("/") { row ->
        buildString {
            var empty = 0
            for (cell in row) {
                if (cell.isEmpty()) empty++
                else {
                    if (empty > 0) {
                        append(empty)
                        empty = 0
                    }
                    append(cell)
                }
            }
            if (empty > 0) append(empty)
        }
    }

/**
 * Casas a corrigir durante a arrumação: onde a leitura do Chessnut ([chessnut], no referencial do tabuleiro)
 * difere da posição esperada ([expected], no referencial do jogo). Sem leitura, ou com leitura inválida, não marca nada.
 * Saem no referencial do jogo, o mesmo em que a tela desenha as casas.
 */
fun squaresToArrange(chessnut: String?, expected: String, orientation: BoardOrientation?): Set<String> {
    chessnut ?: return emptySet()
    val current = if (orientation == BoardOrientation.Rotated) rotatePlacement180(chessnut) else chessnut
    return differingSquares(current, expected).orEmpty()
}
