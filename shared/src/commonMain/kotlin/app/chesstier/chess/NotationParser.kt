package app.chesstier.chess

enum class NotationKind { MoveNumber, Move }

/** [start, end) range of [text] holding a notation token. */
data class NotationSpan(val start: Int, val end: Int, val kind: NotationKind, val text: String)

/**
 * Finds Portuguese algebraic notation (Cf3, exd5, O-O, e8=D, 4., ...c5) inside free text.
 * Pieces are R, D, T, B, C; a token only counts when it is not glued to other letters or digits,
 * so words ("de", "Dama") and years never match. A move number counts only when a move follows it.
 */
object NotationParser {
    private val MOVE = Regex("""O-O-O|O-O|[RDTBC]?[a-h]?[1-8]?x?[a-h][1-8](?:=[DTBC])?[+#]?""")
    private val NUMBER = Regex("""\d{1,3}\.{1,3}|\.{3}""")

    fun parse(text: String): List<NotationSpan> {
        val moves = MOVE.findAll(text).filter { isStandalone(text, it.range.first, it.range.last + 1) }
            .map { NotationSpan(it.range.first, it.range.last + 1, NotationKind.Move, it.value) }.toList()
        val numbers = NUMBER.findAll(text)
            .filter { isStandalone(text, it.range.first, it.range.last + 1, trailingOk = true) }
            .map { NotationSpan(it.range.first, it.range.last + 1, NotationKind.MoveNumber, it.value) }
            .filter { n -> moves.any { m -> m.start >= n.end && text.substring(n.end, m.start).isBlank() } }
            .toList()
        return (moves + numbers).sortedBy { it.start }
    }

    /** Not glued to a letter or digit on either side (a dot after a number may touch the move: "4.e5"). */
    private fun isStandalone(text: String, start: Int, end: Int, trailingOk: Boolean = false): Boolean {
        val before = text.getOrNull(start - 1)
        val after = text.getOrNull(end)
        val leftOk = before == null || !(before.isLetterOrDigit() || (trailingOk && before == '.'))
        val rightOk = after == null || !after.isLetterOrDigit() || trailingOk
        return leftOk && rightOk
    }
}
