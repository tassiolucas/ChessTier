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

    /** Next position for [stopKey] or null when the pack has none of the theme at all. */
    fun next(stopKey: String, pack: LessonPack, themes: Set<String>, count: Int): LessonPosition? {
        val themed = pack.select(themes, Int.MIN_VALUE..Int.MAX_VALUE)
        if (themed.isEmpty()) return null
        var seen = used.getOrPut(stopKey) { mutableSetOf() }
        if (themed.all { it.id in seen }) {
            log("lesson $stopKey: every position of the theme was used, starting over")
            seen = mutableSetOf<String>().also { used[stopKey] = it }
        }
        var margin = 0
        while (true) {
            val band = (pack.ratingBand.first - margin)..(pack.ratingBand.last + margin)
            val inBand = pack.select(themes, band)
            val pick = inBand.firstOrNull { it.id !in seen }
            if (pick != null && (inBand.size >= count || inBand.size == themed.size)) {
                if (margin > 0) log("lesson $stopKey: widened the band $band (+-$margin) to reach $count positions, found ${inBand.size}")
                seen += pick.id
                return pick
            }
            margin += STEP
        }
    }

    private companion object {
        const val STEP = 100
    }
}
