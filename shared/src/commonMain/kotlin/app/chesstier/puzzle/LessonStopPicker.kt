package app.chesstier.puzzle

import app.chesstier.platform.logInfo

/**
 * Draws the positions of a lesson's puzzle stop from the floor pack: its theme, the floor band, easiest first, and no
 * repeat inside the session (the picker lives as long as the facade). Too few positions in the band: the band widens
 * by [STEP] on each side until there are enough, and the widening is logged.
 */
class LessonStopPicker(private val log: (String) -> Unit = ::logInfo) {
    private val used = mutableMapOf<String, MutableSet<String>>()

    /** Forgets the positions already drawn for [stopKey]: the next draw is the easiest again (redo of a lesson). */
    fun reset(stopKey: String) {
        used.remove(stopKey)
    }

    /**
     * Next position for [stopKey] or null when the pack has none of the theme at all. [reserved] are the positions of
     * the floor's earlier stops (#536): they are skipped, unless that would leave the stop with nothing to draw.
     */
    fun next(stopKey: String, pack: LessonPack, themes: Set<String>, count: Int, reserved: Set<String> = emptySet()): LessonPosition? {
        val all = pack.select(themes, Int.MIN_VALUE..Int.MAX_VALUE)
        if (all.isEmpty()) return null
        val fresh = all.filter { it.id !in reserved }
        if (fresh.isEmpty()) log("lesson $stopKey: every position of the theme belongs to an earlier lesson, sharing")
        var seen = used.getOrPut(stopKey) { mutableSetOf() }
        // Esgotadas as livres, as reservadas por lições anteriores entram antes de recomeçar: a última posição não repete (#639).
        val themed = fresh.takeIf { f -> f.isNotEmpty() && f.any { it.id !in seen } } ?: all.takeIf { a -> a.any { it.id !in seen } } ?: fresh.ifEmpty { all }
        val allowed = themed.mapTo(HashSet()) { it.id }
        if (themed.all { it.id in seen }) {
            log("lesson $stopKey: every position of the theme was used, starting over")
            seen = mutableSetOf<String>().also { used[stopKey] = it }
        }
        var margin = 0
        while (true) {
            val band = (pack.ratingBand.first - margin)..(pack.ratingBand.last + margin)
            val inBand = pack.select(themes, band)
            val pick = inBand.firstOrNull { it.id in allowed && it.id !in seen }
            if (pick != null && (inBand.size >= count || inBand.size == all.size)) {
                if (margin > 0) log("lesson $stopKey: widened the band $band (+-$margin) to reach $count positions, found ${inBand.size}")
                seen += pick.id
                return pick
            }
            margin += STEP
        }
    }

    companion object {
        private const val STEP = 100

        /**
         * The positions the [earlier] stops of a floor (theme, position count, in lesson order) draw from [pack], so a
         * later stop can skip them whatever order the stops are opened in.
         */
        fun reservedBy(pack: LessonPack, earlier: List<Pair<Set<String>, Int>>): Set<String> {
            val picker = LessonStopPicker {}
            val taken = LinkedHashSet<String>()
            earlier.forEachIndexed { i, (themes, count) ->
                repeat(count) { picker.next("#$i", pack, themes, count, taken.toSet())?.let { taken += it.id } }
            }
            return taken
        }
    }
}
