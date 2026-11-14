package app.chesstier.training

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.game.PlayerColor

/** One exercise: the side to move in [fen] plays any of [answers] to solve it. Built once, so an invalid bank fails fast. */
data class LessonPosition(val fen: String, val answers: Set<Move>) {
    init {
        val game = ChessGame.fromFen(fen)
        require(answers.isNotEmpty()) { "a position needs at least one answer" }
        require(answers.all { game.isLegal(it) }) { "illegal answer in $fen" }
    }

    companion object {
        /** Builds a position from UCI answers; fails on malformed UCI. */
        fun of(fen: String, vararg uci: String): LessonPosition =
            LessonPosition(fen, uci.map { requireNotNull(Move.fromUci(it)) { "bad uci $it" } }.toSet())
    }
}

/**
 * A position being played. Immutable: [attempt] returns the next state. A wrong move leaves the board untouched and
 * counts; after [HINT_AFTER] wrong moves the answer is hinted. A promotion counts only as the exact piece chosen.
 */
class PositionDrill private constructor(
    val position: LessonPosition,
    private val game: ChessGame,
    val wrongAttempts: Int,
    val solved: Boolean,
) {
    val placement: String get() = game.placement
    val userColor: PlayerColor =
        if (ChessGame.fromFen(position.fen).sideToMove == 'w') PlayerColor.WHITE else PlayerColor.BLACK

    /** Origin and destination of an answer, once the player has missed [HINT_AFTER] times. */
    val hint: Pair<String, String>?
        get() = if (solved || wrongAttempts < HINT_AFTER) null else position.answers.first().let { it.from to it.to }

    fun canPick(square: String): Boolean {
        val piece = game.pieceAt(square) ?: return false
        return !solved && piece.isUpperCase() == (userColor == PlayerColor.WHITE)
    }

    fun targetsFrom(square: String): Set<String> =
        if (!canPick(square)) emptySet() else game.legalMoves().filter { it.from == square }.map { it.to }.toSet()

    /** The pieces to choose from when from->to is a promotion; empty otherwise. */
    fun promotionChoices(from: String, to: String): List<Char> = game.promotionChoices(from, to)

    fun attempt(from: String, to: String, promotion: Char? = null): PositionDrill {
        if (solved) return this
        val move = game.legalMoves().firstOrNull { it.from == from && it.to == to && it.promotion == promotion } ?: return this
        if (move !in position.answers) return PositionDrill(position, game, wrongAttempts + 1, solved = false)
        val after = game.copy().also { it.applyMove(move) }
        return PositionDrill(position, after, wrongAttempts, solved = true)
    }

    companion object {
        const val HINT_AFTER = 2

        fun start(position: LessonPosition) = PositionDrill(position, ChessGame.fromFen(position.fen), 0, solved = false)
    }
}
