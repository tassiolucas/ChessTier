package app.chesstier.training.session

/** One picture of the board while a move settles: [moved] is the move just played (highlighted), [holdMs] how long it stays. */
data class BoardFrame(val fen: String, val moved: Pair<String, String>?, val holdMs: Long)

/**
 * What the board shows, in order, after the student's move or when a line starts (#486): the board moves first, and only
 * when the last frame is done does the instruction appear. [completed] marks the end of a phase, line or pile: the last
 * frame is then held longer and the screen says "Fase concluída".
 */
data class Settle(val frames: List<BoardFrame>, val completed: Boolean = false) {
    val lastFen: String get() = frames.last().fen

    /** "Reduce motion": no animation and no wait, only the final position. */
    fun forMotion(reduceMotion: Boolean): Settle =
        if (reduceMotion) Settle(listOf(frames.last().copy(holdMs = 0)), completed) else this
}

object SettleTiming {
    /** Pause with the student's move on the board before the opponent answers. */
    const val BEFORE_REPLY_MS = 650L
    /** Pause after a move that ends nothing, so the new position is seen before the next one shows. */
    const val SETTLE_MS = 450L
    const val CARD_MS = 900L
    /** The line's first opponent move comes in after a short look at the start position. */
    const val LOOK_MS = 350L
    /** Pause that closes a phase, a line or the pile. */
    const val COMPLETED_MS = 1500L
}
