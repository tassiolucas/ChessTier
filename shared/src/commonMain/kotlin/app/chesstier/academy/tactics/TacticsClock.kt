package app.chesstier.academy.tactics

/**
 * Seconds as m:ss ("3:05"), for the cycle times of the Tactics (AC-TRE-34). Built in code: the string resources only swap plain
 * `%1$d`, so the padded `%2$02d` of the old format reached the screen as it was written ("3:%2$02d").
 */
fun clockOf(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}
