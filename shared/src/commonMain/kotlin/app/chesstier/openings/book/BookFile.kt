package app.chesstier.openings.book

/**
 * The book file (`openings/book` on R2, and the copy embedded in the app). Text, one record per line:
 * `kind TAB eco TAB name TAB studyId TAB shared TAB moves`, where `shared` is how many leading moves repeat the
 * previous record (lines are sorted by moves, so most of each line is omitted). `#` lines after the header are comments.
 * Boundary: a wrong header rejects the file; a malformed record is skipped.
 */
object BookFile {
    const val HEADER = "# chesstier-opening-book v1"

    fun format(lines: List<BookLine>, comments: List<String> = emptyList()): String = buildString {
        append(HEADER).append('\n')
        comments.forEach { append("# ").append(it).append('\n') }
        var previous = emptyList<String>()
        for (line in lines.sortedWith(BookLine.ORDER)) {
            val shared = line.san.zip(previous).takeWhile { (a, b) -> a == b }.size
            append(line.kind.code).append('\t').append(line.eco).append('\t').append(line.name).append('\t')
                .append(line.studyId.orEmpty()).append('\t').append(shared).append('\t')
                .append(line.san.drop(shared).joinToString(" ")).append('\n')
            previous = line.san
        }
    }

    /** The lines of [text] in file order; null when it is not a book file of this version. */
    fun parse(text: String): List<BookLine>? {
        val rows = text.lineSequence()
        if (rows.firstOrNull() != HEADER) return null
        val lines = mutableListOf<BookLine>()
        var previous = emptyList<String>()
        for (row in rows.drop(1)) {
            if (row.isBlank() || row.startsWith("#")) continue
            val line = record(row, previous) ?: continue
            lines += line
            previous = line.san
        }
        return lines
    }

    private fun record(row: String, previous: List<String>): BookLine? {
        val cols = row.split('\t')
        if (cols.size != 6) return null
        val kind = cols[0].singleOrNull()?.let(LineKind::of) ?: return null
        val shared = cols[4].toIntOrNull()?.takeIf { it in 0..previous.size } ?: return null
        val moves = previous.take(shared) + cols[5].split(' ').filter { it.isNotEmpty() }
        if (moves.isEmpty() || cols[1].isBlank() || cols[2].isBlank()) return null
        return BookLine(kind, cols[1], cols[2], moves, cols[3].ifEmpty { null })
    }
}
