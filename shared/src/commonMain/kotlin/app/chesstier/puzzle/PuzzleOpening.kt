package app.chesstier.puzzle

/** Where the opening of a puzzle position is: the opponent's move first, "your turn" only after it (#480). */
enum class OpeningStage { BEFORE_SETUP, SETUP_SHOWN, READY }

/**
 * Opening sequence of one puzzle position: the board shows the position before the opponent's move, the move is
 * played and stays highlighted, and only then does the player get the objective and can move or ask for a hint.
 * Without a [lead] there is nothing to show and it starts [OpeningStage.READY].
 */
class PuzzleOpening(val lead: PuzzleLead?, val stage: OpeningStage = if (lead == null) OpeningStage.READY else OpeningStage.BEFORE_SETUP) {
    val ready: Boolean get() = stage == OpeningStage.READY

    fun advance() = when (stage) {
        OpeningStage.BEFORE_SETUP -> PuzzleOpening(lead, OpeningStage.SETUP_SHOWN)
        else -> PuzzleOpening(lead, OpeningStage.READY)
    }

    /** FEN the board draws: the one before the opponent's move until it is played, then [current]. */
    fun fenToShow(current: String): String = if (stage == OpeningStage.BEFORE_SETUP && lead != null) lead.fenBefore else current

    /** The opponent's move stays marked once played, until the player moves (the position then differs from [startFen]). */
    fun highlight(current: String, startFen: String): Pair<String, String>? =
        lead?.takeIf { stage != OpeningStage.BEFORE_SETUP && current == startFen }?.let { it.move.from to it.move.to }
}
