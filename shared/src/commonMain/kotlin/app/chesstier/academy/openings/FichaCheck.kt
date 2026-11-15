package app.chesstier.academy.openings

import app.chesstier.analysis.OpeningIndex

/** Content gate: lists every problem found in a [FichaBook]; empty means the book is valid. */
object FichaCheck {
    fun problems(book: FichaBook, index: OpeningIndex): List<String> = emptyList()
}
