package app.chesstier.academy.openings

import app.chesstier.chess.Move

/** What happened to a move offered to [LineTrainer]. */
sealed interface TrainStep {
    /** The move is on the line (or a known transposition); [reply] is the app's answer in English SAN, null when none. */
    data class Accepted(val reply: String?, val finished: Boolean) : TrainStep
    /** The move is not on the line; [expectedSan] is what the line plays here (English SAN). */
    data class Rejected(val expectedSan: String) : TrainStep
}

/** "Treinar a linha": the player plays one side of a ficha's lines against the app. */
class LineTrainer private constructor() {
    val fen: String get() = ""
    val finished: Boolean get() = false

    /** The app's move when it is the app's turn (e.g. the first move when the player has the Black pieces). */
    fun appMove(): String? = null

    fun play(move: Move): TrainStep = TrainStep.Rejected("")

    companion object {
        fun of(ficha: Ficha, player: FichaSide): LineTrainer? = null
    }
}
