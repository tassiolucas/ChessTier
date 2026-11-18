package app.chesstier.training.session

import app.chesstier.academy.openings.PortugueseNotation

/** Text of the training heading, built outside the screen. */
object TrainingHeading {
    private const val SHOWN_PLIES = 5

    /** `e4 e5 Nf3 Nc6 Bc4 Bc5` → `1.e4 e5 2.Cf3 Cc6 3.Bc4` (Portuguese piece letters, the first [plies] half-moves). */
    fun moves(pgn: String, plies: Int = SHOWN_PLIES): String =
        pgn.split(' ').filter { it.isNotEmpty() }.take(plies).withIndex().joinToString(" ") { (i, san) ->
            val move = PortugueseNotation.fromSan(san)
            if (i % 2 == 0) "${i / 2 + 1}.$move" else move
        }
}
