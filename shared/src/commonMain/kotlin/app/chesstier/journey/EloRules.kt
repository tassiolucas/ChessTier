package app.chesstier.journey

import app.chesstier.game.TimeControl
import kotlin.math.pow
import kotlin.math.roundToInt

/** Clock class of a game; faster clocks pay a bigger share on top of a gain (never on a loss). */
enum class ClockClass(val bonusPercent: Int) {
    NONE(0), CLASSIC(10), RAPID(25), BLITZ(50), BULLET(100);

    companion object {
        /** Lichess-style estimate: base + 40 increments. Under 3 min bullet, under 10 blitz, under 25 rapid, else classic. */
        fun of(clock: TimeControl?): ClockClass {
            if (clock == null) return NONE
            val seconds = (clock.initialMs + 40 * clock.incrementMs) / 1000
            return when {
                seconds < 180 -> BULLET
                seconds < 600 -> BLITZ
                seconds < 1500 -> RAPID
                else -> CLASSIC
            }
        }
    }
}

/** What the "tank" shows: [elo] inside the band [from]..[ceiling] of the current tutor. */
data class EloMeter(val elo: Int, val from: Int, val ceiling: Int) {
    val fraction: Float get() = if (ceiling <= from) 1f else ((elo - from).toFloat() / (ceiling - from)).coerceIn(0f, 1f)
    val full: Boolean get() = elo >= ceiling
}

/** Pure Elo rules (#367). Formulas are documented in the PR. */
object EloRules {
    const val START = 0
    const val ACADEMY_GAIN = 8
    const val LESSON_WIN_GAIN = 10
    const val LESSON_LOSS = 2
    const val GAME_K = 32

    /** The current tutor's top Elo; it only moves up when that tutor's challenge is won. */
    fun ceiling(journey: JourneyProgress): Int = tutor(journey).eloMax

    /** The current tutor's bottom Elo: what earlier insignias already secured. Nothing takes the player under it. */
    fun bandFloor(journey: JourneyProgress): Int = tutor(journey).eloMin

    fun meter(elo: Int, journey: JourneyProgress): EloMeter = EloMeter(clamp(elo, journey), bandFloor(journey), ceiling(journey))

    fun clamp(elo: Int, journey: JourneyProgress): Int = elo.coerceIn(bandFloor(journey), ceiling(journey))

    /** Finishing an Academy training: +[ACADEMY_GAIN], never a loss. */
    fun afterAcademy(elo: Int, journey: JourneyProgress): Int = clamp(elo + ACADEMY_GAIN, journey)

    /** Lesson or NPC challenge: +[LESSON_WIN_GAIN] on a win, -[LESSON_LOSS] on a defeat. */
    fun afterLesson(elo: Int, won: Boolean, journey: JourneyProgress): Int =
        clamp(elo + if (won) LESSON_WIN_GAIN else -LESSON_LOSS, journey)

    /**
     * Free game vs a bot: delta = K * (score - expected), expected = 1 / (1 + 10^((bot - elo) / 400)), K = [GAME_K].
     * A positive delta is multiplied by (100 + clock bonus) / 100; a loss carries no bonus.
     */
    fun afterGame(elo: Int, botElo: Int, score: Double, clock: TimeControl?, journey: JourneyProgress): Int {
        val expected = 1.0 / (1.0 + 10.0.pow((botElo - elo) / 400.0))
        val raw = GAME_K * (score - expected)
        val scaled = if (raw > 0) raw * (100 + ClockClass.of(clock).bonusPercent) / 100.0 else raw
        return clamp(elo + scaled.roundToInt(), journey)
    }

    private fun tutor(journey: JourneyProgress): Opponent =
        checkNotNull(Roster.forFloor(journey.currentFloor)) { "no tutor for floor ${journey.currentFloor}" }
}

/** An Elo rise to celebrate (#367): [reachedCeiling] means the tank is full and only the tutor's challenge goes on. */
data class EloChange(val before: Int, val after: Int, val reachedCeiling: Boolean) {
    val delta: Int get() = after - before
}
