package app.chesstier.academy.notation

import app.chesstier.chess.Move

/** What the player did to answer an exercise. */
sealed interface NotationAnswer {
    data class Square(val square: String) : NotationAnswer
    data class Played(val move: Move) : NotationAnswer
    data class Choice(val index: Int) : NotationAnswer
}

/** One interactive exercise of the notation course. Text shown to the user lives in the pt-BR strings, keyed by [id]. */
sealed interface NotationExercise {
    val id: String
    fun isCorrect(answer: NotationAnswer): Boolean
}

/** "Toque na casa e4": the answer is a tapped square. */
class TapSquare(override val id: String, val target: String) : NotationExercise {
    override fun isCorrect(answer: NotationAnswer): Boolean = false
}

/** "Jogue Cf3": read a Portuguese-notation move [san] and play it on the board at [fen]. */
class PlayMove(override val id: String, val fen: String, val san: String) : NotationExercise {
    override fun isCorrect(answer: NotationAnswer): Boolean = false
}

/** A move is shown on the board ([move] from [fen]); pick its notation among [options]. */
class ChooseNotation(override val id: String, val fen: String, val move: Move, val options: List<String>, val correctIndex: Int) : NotationExercise {
    override fun isCorrect(answer: NotationAnswer): Boolean = false
}
