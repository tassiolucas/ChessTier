package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
        Text(
            label,
            onTextLayout = LocalButtonTextAudit.current ?: {},
            style = ChessTier.type.action,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            textDecoration = if (kind == ButtonKind.Text) TextDecoration.Underline else null,
        )
    }
}
