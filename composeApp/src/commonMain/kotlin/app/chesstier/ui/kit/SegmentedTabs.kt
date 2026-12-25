package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier

/** Segmented selector of the design (6e "Motivos / Mates / Fase"): one framed row, the chosen segment filled with ink. */
@Composable
fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, tags: List<String> = emptyList(),
    /** Four short words in a row need a smaller size at font 1.3; the 3 of 6e keep the action size. */
    size: TextUnit = TextUnit.Unspecified,
) {
    Row(modifier.fillMaxWidth().border(2.dp, ChessTier.colors.ink)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .background(if (on) ChessTier.colors.ink else ChessTier.colors.bubble)
                    .clickable(role = Role.Tab, onClick = { onSelect(i) })
                    .semantics { this.selected = on }
                    .then(tags.getOrNull(i)?.let { Modifier.testTag(it) } ?: Modifier),
                contentAlignment = Alignment.Center,
            ) {
                val style = ChessTier.type.action.copy(color = if (on) ChessTier.colors.bubble else ChessTier.colors.ink)
                Text(label, style = if (size == TextUnit.Unspecified) style else style.copy(fontSize = size), maxLines = 1)
            }
        }
    }
}
