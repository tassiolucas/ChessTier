package app.chesster.chess

/**
 * Núcleo de xadrez em Kotlin puro (commonMain) para iOS/Android.
 * Focado em validação de lances a partir de placement FEN (tabuleiro físico).
 */

data class Move(val from: String, val to: String, val promotion: Char? = null) {
    fun uci(): String = buildString {
        append(from)
        append(to)
        promotion?.let { append(it) }
    }
}

class ChessGame(initialPlacement: String = STARTING_PLACEMENT) {
    var placement: String = initialPlacement
        private set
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

    fun boardMatrix(): List<List<String>> = fenPlacementToMatrix(placement)

    fun legalMoves(): List<Move> {
        val matrix = boardMatrix()
        val moves = mutableListOf<Move>()
        for (rank in 0 until 8) {
            for (file in 0 until 8) {
                val piece = matrix[rank][file]
                if (piece.isEmpty()) continue
                val isWhite = piece[0].isUpperCase()
                if (isWhite != (sideToMove == 'w')) continue
                val from = squareName(file, rank)
                generateForPiece(matrix, rank, file, piece, from, moves)
            }
        }
        return moves.filter { wouldBeLegal(it) }
    }

    fun applyMove(move: Move): Boolean {
        if (!wouldBeLegal(move)) return false
        applyMoveInternal(move)
        return true
    }

    private fun wouldBeLegal(move: Move): Boolean {
        val copy = copyGame()
        copy.applyMoveInternal(move)
        val mover = if (copy.sideToMove == 'w') 'b' else 'w'
        return !copy.isInCheck(mover)
    }

    private fun applyMoveInternal(move: Move) {
        val matrix = boardMatrix().map { it.toMutableList() }.toMutableList()
        val piece = matrix[squareRank(move.from)][squareFile(move.from)]
        val captured = matrix[squareRank(move.to)][squareFile(move.to)]
        val movingWhite = piece[0].isUpperCase()

        matrix[squareRank(move.to)][squareFile(move.to)] = piece
        matrix[squareRank(move.from)][squareFile(move.from)] = ""

        if (piece.equals("K", ignoreCase = true) && kotlin.math.abs(squareFile(move.from) - squareFile(move.to)) == 2) {
            val rookFromFile = if (squareFile(move.to) > squareFile(move.from)) 7 else 0
            val rookToFile = if (squareFile(move.to) > squareFile(move.from)) 5 else 3
            matrix[squareRank(move.from)][rookToFile] = matrix[squareRank(move.from)][rookFromFile]
            matrix[squareRank(move.from)][rookFromFile] = ""
        }

        if (piece.equals("P", ignoreCase = true) && move.from[0] != move.to[0] && captured.isEmpty()) {
            val epRank = squareRank(move.from)
            val epFile = squareFile(move.to)
            matrix[epRank][epFile] = ""
        }

        if (move.promotion != null) {
            matrix[squareRank(move.to)][squareFile(move.to)] =
                if (movingWhite) move.promotion.uppercaseChar().toString()
                else move.promotion.lowercaseChar().toString()
        }

        placement = matrixToPlacement(matrix)
        sideToMove = if (sideToMove == 'w') 'b' else 'w'
        if (sideToMove == 'w') fullmoveNumber++
        halfmoveClock = if (piece.equals("P", ignoreCase = true) || captured.isNotEmpty()) 0 else halfmoveClock + 1
        updateCastlingRights(move, piece)
        enPassant = "-"
        if (piece.equals("P", ignoreCase = true) && kotlin.math.abs(squareRank(move.from) - squareRank(move.to)) == 2) {
            val epRank = (squareRank(move.from) + squareRank(move.to)) / 2
            enPassant = squareName(squareFile(move.from), epRank)
        }
    }

    fun isCheckmate(): Boolean = isInCheck(sideToMove) && legalMoves().isEmpty()
    fun isStalemate(): Boolean = !isInCheck(sideToMove) && legalMoves().isEmpty()
    fun isDrawByRule(): Boolean = halfmoveClock >= 100
    fun inCheck(): Boolean = isInCheck(sideToMove)

    private fun updateCastlingRights(move: Move, piece: String) {
        var c = castling
        fun remove(ch: Char) {
            c = c.replace(ch.toString(), "")
        }
        if (piece.equals("K", ignoreCase = true)) {
            if (movingWhite(piece)) {
                remove('K'); remove('Q')
            } else {
                remove('k'); remove('q')
            }
        }
        if (piece.equals("R", ignoreCase = true)) {
            when (move.from) {
                "a1" -> remove('Q')
                "h1" -> remove('K')
                "a8" -> remove('q')
                "h8" -> remove('k')
            }
        }
        castling = c.ifEmpty { "-" }
    }

    private fun movingWhite(piece: String) = piece[0].isUpperCase()

    private fun copyGame(): ChessGame {
        val g = ChessGame(placement)
        g.sideToMove = sideToMove
        g.fullmoveNumber = fullmoveNumber
        g.halfmoveClock = halfmoveClock
        g.castling = castling
        g.enPassant = enPassant
        return g
    }

    private fun isInCheck(forWhite: Char): Boolean {
        val matrix = boardMatrix()
        val kingSquare = findKing(matrix, forWhite == 'w') ?: return false
        val attacker = if (forWhite == 'w') 'b' else 'w'
        return squareAttacked(matrix, kingSquare, attacker)
    }

    private fun findKing(matrix: List<List<String>>, white: Boolean): Pair<Int, Int>? {
        val target = if (white) "K" else "k"
        for (r in 0 until 8) {
            for (f in 0 until 8) {
                if (matrix[r][f] == target) return r to f
            }
        }
        return null
    }

    private fun squareAttacked(matrix: List<List<String>>, square: Pair<Int, Int>, bySide: Char): Boolean {
        val (tr, tf) = square
        for (rank in 0 until 8) {
            for (file in 0 until 8) {
                val p = matrix[rank][file]
                if (p.isEmpty()) continue
                val white = p[0].isUpperCase()
                if (white != (bySide == 'w')) continue
                val from = squareName(file, rank)
                val to = squareName(tf, tr)
                val tmp = mutableListOf<Move>()
                generateForPiece(matrix, rank, file, p, from, tmp)
                if (tmp.any { it.to == to }) return true
            }
        }
        return false
    }

    private fun generateForPiece(
        matrix: List<List<String>>,
        rank: Int,
        file: Int,
        piece: String,
        from: String,
        out: MutableList<Move>,
    ) {
        when (piece.lowercase()) {
            "p" -> generatePawn(matrix, rank, file, piece[0].isUpperCase(), from, out)
            "n" -> generateKnight(rank, file, from, out)
            "b" -> generateSlider(matrix, rank, file, from, out, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
            "r" -> generateSlider(matrix, rank, file, from, out, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
            "q" -> generateSlider(
                matrix, rank, file, from, out,
                listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
            )
            "k" -> {
                for (dr in -1..1) {
                    for (df in -1..1) {
                        if (dr == 0 && df == 0) continue
                        addIfEmptyOrCapture(matrix, rank + dr, file + df, from, out)
                    }
                }
                generateCastling(matrix, rank, file, piece[0].isUpperCase(), from, out)
            }
        }
    }

    private fun generateCastling(
        matrix: List<List<String>>,
        rank: Int,
        file: Int,
        white: Boolean,
        from: String,
        out: MutableList<Move>,
    ) {
        val homeRank = if (white) 7 else 0
        if (rank != homeRank || file != 4) return
        val row = matrix[homeRank]
        if (white && castling.contains('K') && row[5].isEmpty() && row[6].isEmpty() && row[7] == "R") {
            out += Move(from, squareName(6, homeRank))
        }
        if (white && castling.contains('Q') && row[1].isEmpty() && row[2].isEmpty() && row[3].isEmpty() && row[0] == "R") {
            out += Move(from, squareName(2, homeRank))
        }
        if (!white && castling.contains('k') && row[5].isEmpty() && row[6].isEmpty() && row[7] == "r") {
            out += Move(from, squareName(6, homeRank))
        }
        if (!white && castling.contains('q') && row[1].isEmpty() && row[2].isEmpty() && row[3].isEmpty() && row[0] == "r") {
            out += Move(from, squareName(2, homeRank))
        }
    }

    private fun generatePawn(
        matrix: List<List<String>>,
        rank: Int,
        file: Int,
        white: Boolean,
        from: String,
        out: MutableList<Move>,
    ) {
        val dir = if (white) -1 else 1
        val startRank = if (white) 6 else 1
        val promoRank = if (white) 0 else 7
        val nr = rank + dir
        if (nr in 0 until 8 && matrix[nr][file].isEmpty()) {
            if (nr == promoRank) {
                for (p in listOf('q', 'r', 'b', 'n')) out += Move(from, squareName(file, nr), p)
            } else {
                out += Move(from, squareName(file, nr))
            }
            if (rank == startRank) {
                val nr2 = rank + 2 * dir
                if (matrix[nr2][file].isEmpty()) out += Move(from, squareName(file, nr2))
            }
        }
        for (df in listOf(-1, 1)) {
            val nf = file + df
            if (nf !in 0 until 8 || nr !in 0 until 8) continue
            val target = matrix[nr][nf]
            if (target.isNotEmpty() && target[0].isUpperCase() != white) {
                if (nr == promoRank) {
                    for (p in listOf('q', 'r', 'b', 'n')) out += Move(from, squareName(nf, nr), p)
                } else {
                    out += Move(from, squareName(nf, nr))
                }
            } else if (enPassant == squareName(nf, nr)) {
                out += Move(from, squareName(nf, nr))
            }
        }
    }

    private fun generateKnight(rank: Int, file: Int, from: String, out: MutableList<Move>) {
        for ((dr, df) in listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)) {
            addIfEmptyOrCapture(boardMatrix(), rank + dr, file + df, from, out)
        }
    }

    private fun generateSlider(
        matrix: List<List<String>>,
        rank: Int,
        file: Int,
        from: String,
        out: MutableList<Move>,
        directions: List<Pair<Int, Int>>,
    ) {
        val white = matrix[rank][file][0].isUpperCase()
        for ((dr, df) in directions) {
            var r = rank + dr
            var f = file + df
            while (r in 0 until 8 && f in 0 until 8) {
                val target = matrix[r][f]
                if (target.isEmpty()) {
                    out += Move(from, squareName(f, r))
                } else {
                    if (target[0].isUpperCase() != white) out += Move(from, squareName(f, r))
                    break
                }
                r += dr
                f += df
            }
        }
    }

    private fun addIfEmptyOrCapture(
        matrix: List<List<String>>,
        rank: Int,
        file: Int,
        from: String,
        out: MutableList<Move>,
    ) {
        if (rank !in 0 until 8 || file !in 0 until 8) return
        val target = matrix[rank][file]
        if (target.isEmpty()) out += Move(from, squareName(file, rank))
        else {
            val movingWhite = matrix[squareRank(from)][squareFile(from)][0].isUpperCase()
            if (target[0].isUpperCase() != movingWhite) out += Move(from, squareName(file, rank))
        }
    }

    companion object {
        const val STARTING_PLACEMENT = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"

        fun fromFen(fen: String): ChessGame {
            val parts = fen.split(' ')
            val g = ChessGame(parts[0])
            if (parts.size > 1 && parts[1].isNotEmpty()) g.sideToMove = parts[1][0]
            if (parts.size > 2) g.castling = parts[2]
            if (parts.size > 3) g.enPassant = parts[3]
            if (parts.size > 4) g.halfmoveClock = parts[4].toIntOrNull() ?: 0
            if (parts.size > 5) g.fullmoveNumber = parts[5].toIntOrNull() ?: 1
            return g
        }

        fun inferMoveFromPlacements(before: ChessGame, newPlacement: String): Move? {
            if (before.placement == newPlacement) return null
            for (move in before.legalMoves()) {
                val copy = ChessGame(before.placement)
                copy.sideToMove = before.sideToMove
                copy.castling = before.castling
                copy.enPassant = before.enPassant
                copy.halfmoveClock = before.halfmoveClock
                copy.fullmoveNumber = before.fullmoveNumber
                copy.applyMove(move)
                if (copy.placement == newPlacement) return move
            }
            return null
        }
    }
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

/** Casa de onde a peça saiu e casa onde ela está agora, quando só uma peça mudou de lugar. */
fun slippedPiece(before: String, after: String): Pair<String, String>? {
    val previous = fenPlacementToMatrix(before)
    val current = fenPlacementToMatrix(after)
    if (previous.size != 8 || current.size != 8) return null
    val vacated = mutableListOf<String>()
    val arrived = mutableListOf<String>()
    for (rank in 0 until 8) {
        if (previous[rank].size != 8 || current[rank].size != 8) return null
        for (file in 0 until 8) {
            if (previous[rank][file] == current[rank][file]) continue
            val name = squareName(file, rank)
            if (previous[rank][file].isNotEmpty() && current[rank][file].isEmpty()) vacated += name
            if (current[rank][file].isNotEmpty() && previous[rank][file] != current[rank][file]) {
                arrived += name
            }
        }
    }
    if (vacated.size != 1 || arrived.size != 1) return null
    val home = vacated[0]
    val landed = arrived[0]
    val homePiece = previous[squareRank(home)][squareFile(home)]
    val landedPiece = current[squareRank(landed)][squareFile(landed)]
    return if (homePiece == landedPiece) home to landed else null
}

fun changedSquares(before: String, after: String): Set<String> {
    val previous = fenPlacementToMatrix(before)
    val current = fenPlacementToMatrix(after)
    if (previous.size != 8 || current.size != 8) return emptySet()
    return buildSet {
        for (rank in 0 until 8) {
            if (previous[rank].size != 8 || current[rank].size != 8) return emptySet()
            for (file in 0 until 8) {
                if (previous[rank][file] != current[rank][file]) add(squareName(file, rank))
            }
        }
    }
}

fun relocatePiece(placement: String, from: String, to: String): String {
    val matrix = fenPlacementToMatrix(placement).map { it.toMutableList() }
    val piece = matrix[squareRank(from)][squareFile(from)]
    matrix[squareRank(from)][squareFile(from)] = ""
    matrix[squareRank(to)][squareFile(to)] = piece
    return matrixToPlacement(matrix)
}

data class AlgebraicToken(val ply: Int, val san: String)

fun algebraicTokens(uciMoves: List<String>): List<AlgebraicToken> {
    val game = ChessGame()
    return uciMoves.mapIndexedNotNull { index, uci ->
        if (uci.length < 4) return@mapIndexedNotNull null
        val move = Move(
            uci.substring(0, 2),
            uci.substring(2, 4),
            if (uci.length >= 5) uci[4] else null,
        )
        val san = describeMove(game, move)
        game.applyMove(move)
        AlgebraicToken(index + 1, san)
    }
}

fun formatAlgebraic(uciMoves: List<String>): String = buildString {
    algebraicTokens(uciMoves).forEach { token ->
        if (token.ply % 2 == 1) {
            if (isNotEmpty()) append(' ')
            append("${token.ply / 2 + 1}. ")
        } else {
            append(' ')
        }
        append(token.san)
    }
}

fun placementAfterPlies(uciMoves: List<String>, plies: Int): String {
    val game = ChessGame()
    uciMoves.take(plies).forEach { uci ->
        if (uci.length < 4) return@forEach
        game.applyMove(
            Move(
                uci.substring(0, 2),
                uci.substring(2, 4),
                if (uci.length >= 5) uci[4] else null,
            ),
        )
    }
    return game.placement
}

fun describeMove(before: ChessGame, move: Move): String {
    val matrix = before.boardMatrix()
    val piece = matrix[squareRank(move.from)][squareFile(move.from)]
    val captured = matrix[squareRank(move.to)][squareFile(move.to)]
    val castle = piece.equals("K", ignoreCase = true) &&
        kotlin.math.abs(move.from[0] - move.to[0]) == 2
    val core = when {
        castle && move.to[0] == 'g' -> "O-O"
        castle -> "O-O-O"
        else -> {
            val letter = pieceLetter(piece)
            val enPassant = letter.isEmpty() && move.from[0] != move.to[0] && captured.isEmpty()
            val capture = captured.isNotEmpty() || enPassant
            buildString {
                append(letter)
                if (letter.isNotEmpty()) append(disambiguate(before, move, piece))
                if (letter.isEmpty() && capture) append(move.from[0])
                if (capture) append('x')
                append(move.to)
                move.promotion?.let { append('=').append(it.uppercaseChar()) }
            }
        }
    }
    val after = ChessGame.fromFen(before.fen())
    after.applyMove(move)
    val suffix = when {
        after.isCheckmate() -> "#"
        after.inCheck() -> "+"
        else -> ""
    }
    return core + suffix
}

private fun pieceLetter(piece: String): String = when (piece.lowercase()) {
    "n" -> "N"
    "b" -> "B"
    "r" -> "R"
    "q" -> "Q"
    "k" -> "K"
    else -> ""
}

private fun disambiguate(before: ChessGame, move: Move, piece: String): String {
    val rivals = before.legalMoves().filter { other ->
        other.to == move.to && other.from != move.from &&
            before.boardMatrix()[squareRank(other.from)][squareFile(other.from)].equals(piece, ignoreCase = true)
    }
    if (rivals.isEmpty()) return ""
    val fileClash = rivals.any { it.from[0] == move.from[0] }
    val rankClash = rivals.any { it.from[1] == move.from[1] }
    return when {
        !fileClash -> move.from[0].toString()
        !rankClash -> move.from[1].toString()
        else -> move.from
    }
}

fun isPieceInHand(before: String, after: String): Boolean {
    val previous = fenPlacementToMatrix(before)
    val current = fenPlacementToMatrix(after)
    if (previous.size != 8 || current.size != 8) return false
    var removed = 0
    var other = 0
    for (rank in 0 until 8) {
        if (previous[rank].size != 8 || current[rank].size != 8) return false
        for (file in 0 until 8) {
            if (previous[rank][file] == current[rank][file]) continue
            if (previous[rank][file].isNotEmpty() && current[rank][file].isEmpty()) removed++
            else other++
        }
    }
    return removed == 1 && other == 0
}

private fun squareFile(square: String) = square[0].code - 'a'.code
private fun squareRank(square: String) = 8 - square[1].digitToInt()
private fun squareName(file: Int, rank: Int) = "${'a' + file}${8 - rank}"

private fun fenPlacementToMatrix(placement: String): List<List<String>> =
    placement.split("/").map { row ->
        buildList {
            for (ch in row) {
                if (ch.isDigit()) repeat(ch.digitToInt()) { add("") }
                else add(ch.toString())
            }
        }
    }

private fun matrixToPlacement(matrix: List<List<String>>): String =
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
