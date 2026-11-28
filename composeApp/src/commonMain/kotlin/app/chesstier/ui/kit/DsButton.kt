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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline

/** Design-system button: dark with a flat shadow when [primary], white with a border otherwise (also used as a selected/unselected choice). */
@Composable
fun DsButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    /** Side padding of the label; rows of several buttons narrow it so a word never breaks in the middle (#715). */
    horizontalPadding: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val colors = ChessTier.colors
    val look = if (primary) Modifier.flatShadow(colors.ink, 3.dp).background(colors.ink)
    else Modifier.background(colors.bubble).hairline(colors.ink)
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f)
            .defaultMinSize(minHeight = MIN_TOUCH_TARGET)
            .then(look)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 4.dp else horizontalPadding, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ChessTier.type.action, color = if (primary) colors.background else colors.ink, textAlign = TextAlign.Center,
        maxLines = if (compact) 1 else Int.MAX_VALUE, softWrap = !compact)
    }
}
