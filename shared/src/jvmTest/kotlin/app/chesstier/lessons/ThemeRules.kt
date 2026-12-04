package app.chesstier.lessons

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/**
 * AC-AUL-37: what "the solution exercises the title's theme" means, in chess rules (never in the position's label).
 * [violation] is null when the first solution move of [fen] satisfies the theme, else why not. Themes without a
 * rule here are only checked by their Lichess tag (listed in [ruleless] so the PR can say which).
 */
object ThemeRules {
    private val values = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9, 'k' to 100)

    /** Themes with a chess-rule predicate. */
    val ruled = setOf(
        LessonTheme.PIECE_LINES, LessonTheme.KNIGHT_MOVES, LessonTheme.LOOSE_PIECE, LessonTheme.PROTECT_PIECE,
        LessonTheme.ESCAPE_CHECK, LessonTheme.MATE_IN_ONE, LessonTheme.BACK_RANK_MATE, LessonTheme.PROMOTION,
        LessonTheme.UNDER_PROMOTION, LessonTheme.EN_PASSANT, LessonTheme.LADDER_MATE,
    )

    /** The theme shows anywhere in the player's line (Lichess tags the whole puzzle), not only in its first move. */
    private fun lineViolation(theme: LessonTheme, fen: String, solution: List<String>): String? {
        val game = ChessGame.fromFen(fen)
        var found = false
        solution.forEachIndexed { i, uci ->
            val move = Move.fromUci(uci) ?: return "not a move: $uci"
            if (!game.isLegal(move)) return "illegal: $uci"
            val piece = game.pieceAt(move.from)!!
            if (i % 2 == 0) when (theme) {
                LessonTheme.UNDER_PROMOTION -> if (move.promotion != null && move.promotion != 'q') found = true
                LessonTheme.EN_PASSANT -> if (piece.lowercaseChar() == 'p' && move.from[0] != move.to[0] && game.pieceAt(move.to) == null) found = true
                else -> Unit
            }
            game.applyMove(move)
        }
        if (theme == LessonTheme.LADDER_MATE) {
            val last = Move.fromUci(solution.last())!!
            val g = ChessGame.fromFen(fen); solution.dropLast(1).forEach { g.applyMove(Move.fromUci(it)!!) }
            val mover = g.pieceAt(last.from)!!.lowercaseChar()
            g.applyMove(last)
            return if (g.isCheckmate() && mover in "rq") null else "the line does not end in a rook or queen mate"
        }
        return if (found) null else "the line never shows ${theme.name}"
    }

    fun violation(theme: LessonTheme, fen: String, solution: List<String>): String? {
        if (theme == LessonTheme.LADDER_MATE || theme == LessonTheme.EN_PASSANT || theme == LessonTheme.UNDER_PROMOTION) return lineViolation(theme, fen, solution)
        val game = ChessGame.fromFen(fen)
        val move = Move.fromUci(solution.first()) ?: return "not a move: ${solution.first()}"
        if (!game.isLegal(move)) return "illegal: ${move.uci()}"
        val piece = game.pieceAt(move.from)!!
        val kind = piece.lowercaseChar()
        val after = game.copy().also { it.applyMove(move) }
        return when (theme) {
            LessonTheme.PIECE_LINES -> when {
                kind !in "rbq" -> "the move is by a $kind, not a rook, bishop or queen"
                else -> null
            }
            LessonTheme.KNIGHT_MOVES -> if (kind !in "nkp") "the move is by a $kind, not a knight, king or pawn" else null
            LessonTheme.LOOSE_PIECE -> {
                val victim = game.pieceAt(move.to)
                when {
                    victim == null || victim.lowercaseChar() == 'k' -> "not a capture of a piece"
                    !recapturers(after, move.to).isEmpty() -> "the captured piece was defended (recaptured on ${move.to})"
                    else -> null
                }
            }
            LessonTheme.PROTECT_PIECE -> protectViolation(game, move)
            LessonTheme.ESCAPE_CHECK -> when {
                !game.inCheck() -> "the player is not in check"
                after.inCheck() -> "still in check"
                else -> null
            }
            LessonTheme.MATE_IN_ONE -> when {
                kind != 'q' -> "mate by a $kind, not the queen"
                !after.isCheckmate() -> "not a checkmate"
                else -> null
            }
            LessonTheme.BACK_RANK_MATE -> {
                val kingRank = after.kingSquare()?.get(1)
                when {
                    !after.isCheckmate() -> "not a checkmate"
                    kingRank != '8' && kingRank != '1' -> "the mated king is not on its back rank"
                    else -> null
                }
            }
            LessonTheme.PROMOTION -> if (move.promotion == null) "no promotion" else null
            else -> null
        }
    }

    /** Opponent legal moves that capture on [square] right now (the side to move of [game]). */
    private fun recapturers(game: ChessGame, square: String) = game.legalMoves().filter { it.to == square }

    /** True when the side to move of [game] can win material by a capture: takes an undefended piece or a bigger one with a smaller. */
    fun hasWinningCapture(game: ChessGame): Boolean = game.legalMoves().any { m ->
        val victim = game.pieceAt(m.to) ?: return@any false
        val mover = game.pieceAt(m.from)!!
        val after = game.copy().also { it.applyMove(m) }
        val defended = after.legalMoves().any { it.to == m.to }
        !defended || (values[victim.lowercaseChar()]!! > values[mover.lowercaseChar()]!!)
    }

    /** The player's moves after which the opponent has no winning capture and the player is not in check: "the piece is safe". */
    fun savingMoves(game: ChessGame): List<Move> = game.legalMoves().filter { m ->
        val after = game.copy().also { it.applyMove(m) }
        !after.isCheckmate() && !hasWinningCapture(after) && !after.inCheck()
    }

    private fun protectViolation(game: ChessGame, move: Move): String? {
        if (!hasWinningCaptureForOpponent(game)) return "no piece of the player is attacked"
        return if (move in savingMoves(game)) null else "the move leaves a piece attacked"
    }

    /** True when the opponent of the side to move would win material if it were the opponent's turn now. */
    fun hasWinningCaptureForOpponent(game: ChessGame): Boolean {
        val flipped = ChessGame.fromFen(game.fen().split(' ').toMutableList().also {
            it[1] = if (it[1] == "w") "b" else "w"; it[3] = "-"
        }.joinToString(" "))
        return hasWinningCapture(flipped)
    }

    private fun ChessGame.kingSquare(): String? {
        val k = if (fen().split(' ')[1] == "w") 'K' else 'k'
        for (f in 'a'..'h') for (r in '1'..'8') if (pieceAt("$f$r") == k) return "$f$r"
        return null
    }
}
