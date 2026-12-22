package app.chesstier.academy.tactics

/**
 * Light index of the lesson packs (#610): one entry per position, so the daily puzzle and the Woodpecker cycle
 * pick 1 to 12 positions without reading the ~19.6k rows. Built by `tools/puzzles/build_tactics_index.py`;
 * `TacticsIndexTest` checks it against the packs, which is why a row read from it is not replayed again.
 */
class TacticsIndex private constructor(val entries: List<Entry>) {
    /** Where a position lives: [file] is the pack name without `floor-`/`.tsv` (`03`, `03-built`), [offset] the byte its row starts at. */
    class Entry(val id: String, val file: String, val offset: Int, val rating: Int)

    /** AC-TRE-29 (replaces the one-for-everyone pick): the entry [DailyPuzzle.pickForElo] picks for a player of [elo] who already solved [solved]. */
    fun daily(epochDay: Long, elo: Int, solved: Set<String>): Entry? = DailyPuzzle.pickForElo(entries, epochDay, elo, solved, { it.rating }, { it.id })

    /** The fixed Woodpecker set: the same entries [WoodpeckerSet.of] would take from the full pool. */
    fun cycle(): List<Entry> = WoodpeckerSet.of(entries, { it.rating }, { it.id })

    companion object {
        private const val HEADER = "#tactics-index"
        private const val VERSION = "1"
        private const val NEWLINE = '\n'.code.toByte()

        /** Boundary: null when the header is missing or wrong; malformed rows are dropped. */
        fun parse(tsv: String): TacticsIndex? {
            val lines = tsv.lineSequence().filter { it.isNotBlank() }.iterator()
            val head = if (lines.hasNext()) lines.next().split('\t') else return null
            if (head.size != 2 || head[0] != HEADER || head[1] != VERSION) return null
            val entries = ArrayList<Entry>()
            for (line in lines) {
                val c = line.split('\t')
                if (c.size != 4) continue
                val offset = c[2].toIntOrNull()?.takeIf { it >= 0 } ?: continue
                val rating = c[3].toIntOrNull() ?: continue
                if (c[0].isNotEmpty() && c[1].isNotEmpty()) entries += Entry(c[0], c[1], offset, rating)
            }
            return TacticsIndex(entries)
        }

        /** The row of a pack that starts at [offset], without its line break; null past the end of [pack]. */
        fun rowAt(pack: ByteArray, offset: Int): String? {
            if (offset !in pack.indices) return null
            var end = offset
            while (end < pack.size && pack[end] != NEWLINE) end++
            return pack.decodeToString(offset, end).trimEnd('\r')
        }
    }
}
