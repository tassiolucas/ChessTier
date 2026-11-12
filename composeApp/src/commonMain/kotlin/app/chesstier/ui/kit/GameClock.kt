package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline

/** Formats [seconds] as m:ss ("9:42"); negative values are clamped to zero. */
fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
}

/** Running clock is filled ink with light text; a stopped clock is outlined. */
@Composable
fun GameClock(seconds: Int, running: Boolean, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val frame = if (running) modifier.background(colors.ink) else modifier.hairline(colors.ink)
    Text(
        formatClock(seconds),
        style = ChessTier.type.action.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
        color = if (running) colors.background else colors.ink,
        modifier = frame.defaultMinSize(minHeight = MIN_TOUCH_TARGET).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
