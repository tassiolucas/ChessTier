package app.chesstier.academy.notation

import app.chesstier.academy.openings.PortugueseNotation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** What the player did to answer an exercise. */
sealed interface NotationAnswer {
    data class Square(val square: String) : NotationAnswer
    data class Played(val move: Move) : NotationAnswer
    data class Choice(val index: Int) : NotationAnswer
    data class Sequence(val moves: List<Move>) : NotationAnswer
}

/** One interactive exercise of the notation course. Text shown to the user lives in the pt-BR strings, keyed by [id]. */
sealed interface NotationExercise {
    val id: String
    fun isCorrect(answer: NotationAnswer): Boolean
}

/** "Toque na casa e4": the answer is a tapped square. */
class TapSquare(override val id: String, val target: String) : NotationExercise {
    override fun isCorrect(answer: NotationAnswer): Boolean = answer is NotationAnswer.Square && answer.square == target
}

/** "Jogue Cf3": read a Portuguese-notation move [san] and play it on the board at [fen]. */
class PlayMove(override val id: String, val fen: String, val san: String) : NotationExercise {
    override fun isCorrect(answer: NotationAnswer): Boolean {
        if (answer !is NotationAnswer.Played) return false
        val game = ChessGame.fromFen(fen)
        return game.isLegal(answer.move) && PortugueseNotation.fromSan(game.san(answer.move)) == san
    }
}

/** A move is shown on the board ([move] from [fen]); pick its notation among [options]. */
class ChooseNotation(override val id: String, val fen: String, val move: Move, val options: List<String>, val correctIndex: Int) : NotationExercise {
    init {
        val game = ChessGame.fromFen(fen)
        require(game.isLegal(move) && PortugueseNotation.fromSan(game.san(move)) == options.getOrNull(correctIndex)) { "$id: correct option is not the move's notation" }
    }

    override fun isCorrect(answer: NotationAnswer): Boolean = answer is NotationAnswer.Choice && answer.index == correctIndex
}

/** Multiple choice about reading notation (pieces, game numbering, comment signs). Prompt and options live in the strings by [id]. */
class Quiz(override val id: String, val optionCount: Int, val correctIndex: Int) : NotationExercise {
    init { require(correctIndex in 0 until optionCount) { "$id: correct option out of range" } }

    override fun isCorrect(answer: NotationAnswer): Boolean = answer is NotationAnswer.Choice && answer.index == correctIndex
}

/** "Chegue a esta posição": play the written game [sans] (both sides, White first) from [fen], in order. */
class PlaySequence(override val id: String, val fen: String, val sans: List<String>) : NotationExercise {
    init {
        require(fen.split(" ").getOrNull(1) == "w") { "$id: sequences start with White" }
        require(sans.isNotEmpty()) { "$id: empty sequence" }
    }

    /** The game as written in a score sheet: "1.e4 e5 2.Cf3". */
    val notation: String = sans.chunked(2).mapIndexed { i, pair -> "${i + 1}.${pair.joinToString(" ")}" }.joinToString(" ")

    override fun isCorrect(answer: NotationAnswer): Boolean {
        if (answer !is NotationAnswer.Sequence || answer.moves.size != sans.size) return false
        val game = ChessGame.fromFen(fen)
        return answer.moves.zip(sans).all { (move, san) ->
            game.isLegal(move) && PortugueseNotation.fromSan(game.san(move)) == san && game.applyMove(move)
        }
    }
}
