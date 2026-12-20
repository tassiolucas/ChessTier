package app.chesstier.stars

/** The completion screen's star timeline: one star lands every [STEP_MS], each with its sound. */
object StarReveal {
    const val START_MS = 700L
    const val STEP_MS = 450L

    fun shown(stars: Int, elapsedMs: Long, reduceMotion: Boolean): Int {
        if (reduceMotion) return stars
        if (elapsedMs < START_MS) return 0
        return ((elapsedMs - START_MS) / STEP_MS + 1).toInt().coerceAtMost(stars)
    }

    /** When the last star has landed. */
    fun endMs(stars: Int): Long = if (stars <= 0) 0 else START_MS + (stars - 1) * STEP_MS
}
