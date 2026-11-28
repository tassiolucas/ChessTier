package app.chesstier.openings.book

/**
 * Where a book line comes from. [rank] decides whose name a position shows when several lines end on it
 * (a ficha's own name beats the catalog's), and only [replyable] kinds ever feed the bot's answers.
 */
enum class LineKind(val code: Char, val rank: Int, val replyable: Boolean) {
    /** lichess-org/chess-openings entry (CC0). */
    CATALOG('c', 1, true),
    /** Main line of a training ficha. */
    MAIN('m', 3, true),
    /** Named side line of a ficha. */
    VARIATION('v', 2, true),
    /** A ficha trap: recognised, but the bot never plays it (it is a blunder on purpose). */
    TRAP('t', 0, false);

    companion object {
        fun of(code: Char): LineKind? = entries.firstOrNull { it.code == code }
    }
}

/** One opening line: English SAN moves from the start position; [studyId] is the ficha it belongs to, if any. */
data class BookLine(
    val kind: LineKind,
    val eco: String,
    val name: String,
    val san: List<String>,
    val studyId: String? = null,
) {
    companion object {
        /** Canonical order: by moves, so lines sharing a prefix are neighbours (compact file, one replay per move). */
        val ORDER: Comparator<BookLine> = Comparator { a, b ->
            val common = minOf(a.san.size, b.san.size)
            for (i in 0 until common) {
                val c = a.san[i].compareTo(b.san[i])
                if (c != 0) return@Comparator c
            }
            when {
                a.san.size != b.san.size -> a.san.size - b.san.size
                a.kind != b.kind -> b.kind.rank - a.kind.rank
                else -> a.name.compareTo(b.name)
            }
        }
    }
}
