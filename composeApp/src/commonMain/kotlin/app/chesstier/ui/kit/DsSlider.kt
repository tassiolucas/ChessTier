package app.chesstier.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier

/**
 * Design-system slider (#544): the current value shown above the track, the range ends below it.
 * Drag or tap the bar to jump; [onValueChange] receives the raw position, the caller snaps it to its own steps.
 * TalkBack reads [description] with [valueText].
 */
@Composable
fun DsSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    valueText: String,
    description: String,
    minText: String,
    maxText: String,
    modifier: Modifier = Modifier,
) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(valueText, style = ChessTier.type.characterName.copy(color = colors.ink), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Slider(
            value = value.coerceIn(range),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = colors.ink,
                activeTrackColor = colors.ink,
                inactiveTrackColor = colors.line,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = MIN_TOUCH_TARGET)
                .semantics { contentDescription = description; stateDescription = valueText },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(minText, style = ChessTier.type.plate.copy(color = colors.support))
            Text(maxText, style = ChessTier.type.plate.copy(color = colors.support))
        }
    }
}
