package app.chesstier.ui.kit

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.chesstier.chess.NotationKind
import app.chesstier.chess.NotationParser
import app.chesstier.chess.NotationSpan
import app.chesstier.ui.ChessTier

/** Chip look for notation: mono font on the existing `line` token, no new color. */
@Composable
fun notationSpanStyle(): SpanStyle = SpanStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    background = ChessTier.colors.line.copy(alpha = 0.18f),
)

/** [text] with every notation token styled; moves become tappable when [onMove] is given. */
@Composable
fun rememberNotation(text: String, onMove: ((String) -> Unit)? = null): AnnotatedString {
    val style = notationSpanStyle()
    return remember(text, style, onMove) { buildNotation(text, NotationParser.parse(text), style, onMove) }
}

internal fun buildNotation(text: String, spans: List<NotationSpan>, style: SpanStyle, onMove: ((String) -> Unit)?): AnnotatedString =
    buildAnnotatedString {
        append(text)
        for (s in spans) {
            if (s.kind == NotationKind.Move && onMove != null) {
                addLink(LinkAnnotation.Clickable(s.text, TextLinkStyles(style)) { onMove(s.text) }, s.start, s.end)
            } else {
                addStyle(style, s.start, s.end)
            }
        }
    }

/** Drop-in `Text` that highlights notation; [onMove] receives the tapped move as written. */
@Composable
fun NotationText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    onMove: ((String) -> Unit)? = null,
) = Text(rememberNotation(text, onMove), modifier, style = style)
