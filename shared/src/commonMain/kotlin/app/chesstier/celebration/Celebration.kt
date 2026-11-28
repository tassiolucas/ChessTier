package app.chesstier.celebration

import kotlin.math.PI
import kotlin.math.sin

/** Where the celebration happens; [intensity] scales the confetti and [totalMs] the length (#487). */
enum class CelebrationKind(val intensity: Int, val totalMs: Long) {
    TRAINING(1, 2_000),
    LESSON(1, 2_000),
    EXAM(2, 3_200),
}

/** What the end screen draws at one instant. Every value is 0..1 except [titleScale]. */
data class CelebrationFrame(
    val confetti: Float,
    val titleScale: Float,
    val count: Float,
    val bar: Float,
    /** How far each card has come in, in order. */
    val cards: List<Float>,
) {
    val done get() = cards.all { it >= 1f } && count >= 1f && bar >= 1f

    /** The Elo number shown while it counts from [before] to [after]. */
    fun eloShown(before: Int, after: Int): Int = before + ((after - before) * count).toInt()
}

/**
 * The entrance timeline: pop at 0, confetti falls, the Elo counts and the bar fills, then the cards come in one by one.
 * With [reduceMotion] the final picture shows at once (no movement).
 */
fun celebrationFrame(kind: CelebrationKind, elapsedMs: Long, reduceMotion: Boolean, cardCount: Int): CelebrationFrame {
    if (reduceMotion) return CelebrationFrame(1f, 1f, 1f, 1f, List(cardCount) { 1f })
    val total = kind.totalMs
    val unit = total / 10f // the 2 s of a training are 10 slots of 200 ms
    fun span(from: Float, to: Float) = ((elapsedMs - from * unit) / ((to - from) * unit)).coerceIn(0f, 1f)
    val pop = span(0f, 1.5f)
    return CelebrationFrame(
        confetti = span(0f, 7f),
        titleScale = if (pop >= 1f) 1f else 0.6f + 0.4f * pop + 0.2f * sin(PI.toFloat() * pop), // overshoots past 1.1 and settles at 1
        count = span(1.5f, 5.5f),
        bar = span(1.5f, 5.5f),
        cards = List(cardCount) { i -> span(5.5f + i * 1.5f, 7f + i * 1.5f) },
    )
}

/** Cards of the end screen are three at most, so they all land inside [CelebrationKind.totalMs]. */
const val CELEBRATION_MAX_CARDS = 3

/**
 * The sound rule: plays only with the app voice not muted and the app in the foreground.
 * The media volume is the system's (the player uses the media stream); "reduce motion" does not silence it.
 */
fun shouldPlayCelebrationSound(appMuted: Boolean, inForeground: Boolean): Boolean = !appMuted && inForeground
