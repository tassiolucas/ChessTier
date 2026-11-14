package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.chess.Move
import app.chesstier.resources.Res
import app.chesstier.resources.promotion_bishop
import app.chesstier.resources.promotion_cancel
import app.chesstier.resources.promotion_knight
import app.chesstier.resources.promotion_queen
import app.chesstier.resources.promotion_rook
import app.chesstier.resources.promotion_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A pawn move to the last rank waiting for the player to pick the new piece. */
data class PromotionRequest(val from: String, val to: String, val choices: List<Char>, val white: Boolean)

/** Lifecycle of the picker: [begin] opens it, [pick] yields the chosen move, [cancel] closes it without a move. */
class PromotionFlow {
    var pending: PromotionRequest? by mutableStateOf(null)
        private set

    fun begin(request: PromotionRequest) {
        pending = request
    }

    /** The move to play, or null when there is no request or the piece is not offered. Always closes the picker. */
    fun pick(piece: Char): Move? {
        val request = pending ?: return null
        pending = null
        return if (piece in request.choices) Move(request.from, request.to, piece) else null
    }

    fun cancel() {
        pending = null
    }
}

private fun nameOf(piece: Char): StringResource = when (piece.lowercaseChar()) {
    'q' -> Res.string.promotion_queen
    'r' -> Res.string.promotion_rook
    'b' -> Res.string.promotion_bishop
    else -> Res.string.promotion_knight
}

/** Scrim over the board with the pieces to promote to. Tapping outside the card cancels. */
@Composable
fun PromotionPicker(
    request: PromotionRequest,
    onPick: (Char) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessTier.colors
    val pieceSet = LocalChessStyle.current.pieces
    Box(
        modifier.background(colors.background.copy(alpha = 0.78f))
            .testTag("promotion-scrim").clickable(onClick = onCancel),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.background(colors.bubble, RoundedCornerShape(12.dp))
                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                .clickable(enabled = false) {}
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.promotion_title), style = ChessTier.type.speech, color = colors.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (piece in request.choices) {
                    val name = stringResource(nameOf(piece))
                    val glyph = if (request.white) piece.uppercaseChar() else piece.lowercaseChar()
                    Canvas(
                        Modifier.size(64.dp)
                            .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                            .testTag("promotion-${piece.lowercaseChar()}")
                            .semantics { contentDescription = name }
                            .clickable { onPick(piece) },
                    ) {
                        pieceSet.draw(this, glyph, Rect(Offset.Zero, Size(size.width, size.height)), 1f)
                    }
                }
            }
            Text(
                stringResource(Res.string.promotion_cancel),
                style = ChessTier.type.speech,
                color = colors.support,
                modifier = Modifier.testTag("promotion-cancel").clickable(onClick = onCancel).padding(8.dp),
            )
        }
    }
}
