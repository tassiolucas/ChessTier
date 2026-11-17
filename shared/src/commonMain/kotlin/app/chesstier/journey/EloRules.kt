package app.chesstier.journey

import app.chesstier.game.TimeControl

/** Clock class of a game; faster clocks pay a bigger share on top of a gain (never on a loss). */
enum class ClockClass(val bonusPercent: Int) {
    NONE(0), CLASSIC(10), RAPID(25), BLITZ(50), BULLET(100);

    companion object {
        fun of(clock: TimeControl?): ClockClass = NONE
    }
}

/** What the "tank" shows: [elo] inside the band [from]..[ceiling] of the current tutor. */
data class EloMeter(val elo: Int, val from: Int, val ceiling: Int) {
    val fraction: Float get() = 0f
    val full: Boolean get() = false
}

/** Pure Elo rules (#367). Formulas are documented in the PR. */
object EloRules {
    const val START = 0
    const val ACADEMY_GAIN = 8
    const val LESSON_WIN_GAIN = 10
    const val LESSON_LOSS = 2
    const val GAME_K = 32

    fun ceiling(journey: JourneyProgress): Int = 0
    fun bandFloor(journey: JourneyProgress): Int = 0
    fun meter(elo: Int, journey: JourneyProgress): EloMeter = EloMeter(elo, 0, 0)
    fun clamp(elo: Int, journey: JourneyProgress): Int = elo
    fun afterAcademy(elo: Int, journey: JourneyProgress): Int = elo
    fun afterLesson(elo: Int, won: Boolean, journey: JourneyProgress): Int = elo
    fun afterGame(elo: Int, botElo: Int, score: Double, clock: TimeControl?, journey: JourneyProgress): Int = elo
}
