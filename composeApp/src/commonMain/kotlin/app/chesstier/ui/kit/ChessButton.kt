package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline

/** Button kinds of the V2 kit. One [Primary] per screen; never tinted with a character colour. */
enum class ButtonKind { Primary, Secondary, Text, Locked }

/** Test hook: receives the text layout of every [ChessButton] label (null in production). */
val LocalButtonTextAudit = androidx.compose.runtime.staticCompositionLocalOf<((androidx.compose.ui.text.TextLayoutResult) -> Unit)?> { null }

private const val MIN_LABEL_FIT = 0.7f

@Composable
fun ChessButton(
    label: String,
    kind: ButtonKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 24.dp,
) {
    val colors = ChessTier.colors
    val base = modifier.defaultMinSize(minHeight = MIN_TOUCH_TARGET, minWidth = MIN_TOUCH_TARGET)
    val styled = when (kind) {
        ButtonKind.Primary -> base.background(colors.ink)
        ButtonKind.Secondary -> base.hairline(colors.ink)
        ButtonKind.Text -> base
        ButtonKind.Locked -> base.dashedBorder(colors.support)
    }
    val textColor = when (kind) {
        ButtonKind.Primary -> colors.background
        ButtonKind.Secondary, ButtonKind.Text -> colors.ink
        ButtonKind.Locked -> colors.support
    }
    Box(
        styled.clickable(enabled = kind != ButtonKind.Locked, role = Role.Button, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Shrinks until the label fits the button, so a large system font never clips it (#475).
        var fit by remember(label) { mutableStateOf(1f) }
        val audit = LocalButtonTextAudit.current
        val action = ChessTier.type.action
        Text(
            label,
            onTextLayout = { layout ->
                audit?.invoke(layout)
                if (layout.didOverflowWidth && fit > MIN_LABEL_FIT) fit -= 0.05f
            },
            style = if (fit < 1f && action.fontSize.isSp) action.copy(fontSize = action.fontSize * fit.toDouble()) else action,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            textDecoration = if (kind == ButtonKind.Text) TextDecoration.Underline else null,
        )
    }
}
