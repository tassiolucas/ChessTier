package app.chesstier.training.session

/** One picture of the board while a move settles: [moved] is the move just played (highlighted), [holdMs] how long it stays. */
data class BoardFrame(val fen: String, val moved: Pair<String, String>?, val holdMs: Long)

/** How a card of the pile leaves the table (#489): solved flies out and goes to "Na cabeça"; missed slides to the bottom of the pile. */
enum class CardExit { SOLVED, SENT_BACK }

/**
 * What a leaving card shows (#489). Every card that leaves was solved - a miss only decides where it goes - so the
 * green frame and the ✓ show for both exits; [behindStack] says the card goes behind the pile instead of flying out.
 */
data class ExitLook(val check: Boolean, val greenFrame: Boolean, val behindStack: Boolean)

val CardExit.look: ExitLook get() = ExitLook(check = true, greenFrame = true, behindStack = this == CardExit.SENT_BACK)

/**
 * What the board shows, in order, after the student's move or when a line starts (#486): the board moves first, and only
 * when the last frame is done does the instruction appear. [completed] marks the end of a phase, line or pile: the last
 * frame is then held longer and the screen says "Fase concluída".
 */
data class Settle(
    val frames: List<BoardFrame>, val completed: Boolean = false, val exit: CardExit? = null,
    /** The position before the student's move when the first frame is that move's result (#589): the board slides it in like the opponent's. */
    val from: String? = null,
) {
    val lastFen: String get() = frames.last().fen

    /** "Reduce motion": no animation and no wait, only the final position. */
    fun forMotion(reduceMotion: Boolean): Settle =
        if (reduceMotion) Settle(listOf(frames.last().copy(holdMs = 0)), completed, exit) else this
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
    /** After a mistake the "Jogar de novo" happens by itself after this time, enough to read the explanation (#589). */
    const val AUTO_RETRY_MS = 2500L
}

/** How many cards a pile of [count] draws (#489): 0 = no pile, 1 = one card, more = one layer each up to [MAX]. */
object PileLayers {
    const val MAX = 4
    fun of(count: Int): Int = count.coerceIn(0, MAX)
}
