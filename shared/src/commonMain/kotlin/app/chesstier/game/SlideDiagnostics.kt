package app.chesstier.game

/**
 * Text of the iOS diagnostic line for one piece slide (#923, #924, AC-ANI-01). One line per slide tells the next
 * test on the device whether the slide ran: the duration asked for, whether "reduce motion" is on (system and app),
 * how long it really took and how many frames the animation produced. [frames] <= 1 with [elapsedMs] far from
 * [slideMs] means the frame clock did not drive the tween.
 */
object SlideDiagnostics {
    const val TAG = "ChessTier/iOS"

    fun line(slideMs: Int, reduceMotionSystem: Boolean, reduceMotionApp: Boolean, pieces: Int, elapsedMs: Long, frames: Int): String =
        "slide slideMs=$slideMs reduceMotionSystem=$reduceMotionSystem reduceMotionApp=$reduceMotionApp " +
            "pieces=$pieces elapsedMs=$elapsedMs frames=$frames verdict=${verdict(slideMs, elapsedMs, frames)}"

    /**
     * Reads the end line for the device test: OK (enough frames to see a glide), SLOW_FRAMES (the clock ran but gave
     * about 3 frames or fewer, so the piece looks like it jumps: slow draw, e.g. Debug build) or NO_CLOCK (almost no
     * frame and the tween ended well before [slideMs]: the frame clock did not drive it).
     */
    fun verdict(slideMs: Int, elapsedMs: Long, frames: Int): String = when {
        frames <= 1 && elapsedMs < slideMs / 2 -> "NO_CLOCK"
        frames <= 3 -> "SLOW_FRAMES"
        else -> "OK"
    }

    /** Line logged when a slide starts: what is effective before any frame ran. */
    fun startLine(slideMs: Int, reduceMotionSystem: Boolean, reduceMotionApp: Boolean, pieces: Int): String =
        "slide-start slideMs=$slideMs reduceMotionSystem=$reduceMotionSystem reduceMotionApp=$reduceMotionApp pieces=$pieces"
}
