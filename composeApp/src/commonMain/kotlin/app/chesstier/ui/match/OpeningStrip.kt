package app.chesstier.ui.match

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.openings.book.BookNote
import app.chesstier.openings.book.BookTrail
import app.chesstier.openings.book.LineKind
import app.chesstier.resources.Res
import app.chesstier.resources.book_strip_left_line
import app.chesstier.resources.book_strip_main_line
import app.chesstier.resources.book_strip_out_of_book
import app.chesstier.ui.ChessTier
import org.jetbrains.compose.resources.stringResource

/** Strip above the board of an Academy opening game: the opening recognised after each move and, when it applies, a short remark. */
@Composable
fun OpeningStrip(trail: BookTrail, modifier: Modifier = Modifier) {
    val current = trail.current ?: return
    val title = if (current.kind == LineKind.MAIN) stringResource(Res.string.book_strip_main_line, current.name) else current.name
    val remark = when (val note = trail.note) {
        is BookNote.LeftStudiedLine -> stringResource(Res.string.book_strip_left_line, note.variantName)
        BookNote.OutOfBook -> stringResource(Res.string.book_strip_out_of_book)
        null -> null
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.fillMaxWidth().background(ChessTier.colors.bubble, shape).border(1.dp, ChessTier.colors.line, shape).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(color = ChessTier.colors.ink))
        if (remark != null) Text(remark, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support))
    }
}
