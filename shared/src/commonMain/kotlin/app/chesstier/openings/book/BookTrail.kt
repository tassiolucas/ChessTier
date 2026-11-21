package app.chesstier.openings.book

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** What the opening strip of a book match shows after the moves played so far. */
data class BookTrail(
    /** What the current position is, or the last thing recognised on the way; null before the book knows anything. */
    val current: Recognition?,
    val note: BookNote?,
) {
    companion object {
        val EMPTY = BookTrail(null, null)

        /** Replays [ucis] from the start and reads the trail against [tree] and the ficha being studied ([studiedLine]). */
        fun of(tree: OpeningBookTree, studiedLine: String?, ucis: List<String>): BookTrail {
            val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
            var current: Recognition? = null
            var following = studiedLine != null // still on the studied ficha's line
            var left = false
            var note: BookNote? = null
            for (uci in ucis) {
                val move = Move.fromUci(uci)
                val expected = if (following) tree.bookReply(game, studiedLine) else null
                if (move == null || !game.applyMove(move)) break
                if (following) {
                    // The ficha ending is not leaving it; playing something else while it goes on is.
                    if (expected?.fromStudiedLine != true) following = false
                    else if (expected.move.uci() != uci) { following = false; left = true }
                }
                val here = tree.recognize(game)
                if (here == null) {
                    // Only a trail that was in the book can leave it (the first moves are always known).
                    if (current != null) note = BookNote.OutOfBook
                    continue
                }
                current = here
                note = if (left) BookNote.LeftStudiedLine(here.name) else null
            }
            return BookTrail(current, note)
        }
    }
}

/** A short remark on where the player stands relative to the book. */
sealed interface BookNote {
    /** The player left the studied ficha for the variant [variantName] (still inside the book). */
    data class LeftStudiedLine(val variantName: String) : BookNote

    /** The position is no longer in the book. */
    data object OutOfBook : BookNote
}
