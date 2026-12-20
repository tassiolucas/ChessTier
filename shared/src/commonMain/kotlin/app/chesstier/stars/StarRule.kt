package app.chesstier.stars

/** The star rule of a finished lesson or puzzle (AC-AUL-45): 1 = finished, 2 = no hint, 3 = no hint and no mistake (and on time, where there is a clock). */
object StarRule {
    const val MIN = 1
    const val MAX = 3

    fun of(hintsUsed: Int, mistakes: Int, withinTime: Boolean = true): Int = when {
        hintsUsed > 0 -> 1
        mistakes == 0 && withinTime -> 3
        else -> 2
    }
}

/** Help and mistakes added up over the positions of one lesson run; [stars] is the rule applied to the totals. */
data class StarRun(val hints: Int = 0, val mistakes: Int = 0, val withinTime: Boolean = true) {
    fun afterPosition(hints: Int, mistakes: Int): StarRun = copy(hints = this.hints + hints, mistakes = this.mistakes + mistakes)

    val stars: Int get() = StarRule.of(hints, mistakes, withinTime)
}
