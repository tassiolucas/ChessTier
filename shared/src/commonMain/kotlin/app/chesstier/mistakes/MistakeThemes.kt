package app.chesstier.mistakes

/** One row of the Treino livre theme list (#694): the pending mistakes of [theme], and how many of them are due today. */
data class ThemeGroup(val theme: String, val pending: Int, val due: Int)

/** Groups the player's pending mistakes by theme (#694; the idea of #337, now over the mistake log instead of the lessons' puzzles). */
object MistakeThemes {
    /** Two spellings of a theme (case, spaces at the ends) are one theme. */
    fun keyOf(theme: String): String = theme.trim().lowercase()

    /** One row per theme with something still to learn: most due positions first, then most pending, then by name. */
    fun of(log: MistakeLog, day: Long): List<ThemeGroup> =
        log.pending.groupBy { keyOf(it.theme) }.values
            .map { group -> ThemeGroup(group.first().theme, group.size, group.count { it.dueDay <= day }) }
            .sortedWith(compareByDescending<ThemeGroup> { it.due }.thenByDescending { it.pending }.thenBy { it.theme })

    /** The positions due on [day] of [theme] (every theme when null), in the order of [MistakeLog.due]. */
    fun dueOf(log: MistakeLog, theme: String?, day: Long): List<MistakeEntry> {
        val key = theme?.let(::keyOf)
        return log.due(day).filter { key == null || keyOf(it.theme) == key }
    }
}
