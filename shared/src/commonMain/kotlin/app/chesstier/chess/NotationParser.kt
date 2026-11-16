package app.chesstier.chess

enum class NotationKind { MoveNumber, Move }

/** [start, end) range of [text] holding a notation token. */
data class NotationSpan(val start: Int, val end: Int, val kind: NotationKind, val text: String)

/** Finds Portuguese algebraic notation (Cf3, exd5, O-O, e8=D, 4., ...c5) inside free text. */
object NotationParser {
    fun parse(text: String): List<NotationSpan> = emptyList()
}
