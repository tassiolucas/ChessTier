package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline

enum class MapStopState { Beaten, Current, Locked }

/** Numbered square stop of the map. */
@Composable
fun MapStop(number: Int, state: MapStopState, modifier: Modifier = Modifier) {
    require(number > 0) { "Stop numbers start at 1" }
    val colors = ChessTier.colors
    val frame = when (state) {
        MapStopState.Beaten -> Modifier.background(colors.ink)
        MapStopState.Current -> Modifier.background(colors.accent).hairline(colors.ink)
        MapStopState.Locked -> Modifier.dashedBorder(colors.support)
    }
    val textColor = when (state) {
        MapStopState.Beaten -> colors.background
        MapStopState.Current -> colors.bubble
        MapStopState.Locked -> colors.support
    }
    Box(modifier.size(48.dp).then(frame), contentAlignment = Alignment.Center) {
        Text(
            number.toString(),
            style = ChessTier.type.speech.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
            color = textColor,
        )
    }
}
