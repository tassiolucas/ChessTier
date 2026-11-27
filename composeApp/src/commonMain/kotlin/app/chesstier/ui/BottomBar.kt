package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.navigation.Destination
import app.chesstier.resources.Res
import app.chesstier.resources.nav_academy
import app.chesstier.resources.nav_collectibles
import app.chesstier.resources.nav_free_play
import app.chesstier.resources.nav_home
import app.chesstier.resources.nav_lessons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Presentation of a hub tab in the bottom bar. */
private class TabItem(val tab: Destination.Tab, val label: StringResource, val icon: LineIconKind)

private val TabItems = listOf(
    TabItem(Destination.Home, Res.string.nav_home, LineIconKind.Home),
    TabItem(Destination.FreePlay, Res.string.nav_free_play, LineIconKind.Pawn),
    TabItem(Destination.LessonsMap, Res.string.nav_lessons, LineIconKind.Chalkboard),
    TabItem(Destination.Academy, Res.string.nav_academy, LineIconKind.GradCap),
    TabItem(Destination.Collectibles, Res.string.nav_collectibles, LineIconKind.Diamond),
)

private const val MIN_LABEL_FIT = 0.5f

/** Factor (<= 1) that makes a label of natural width [textWidth] fit a column of [boxWidth] pixels; 1 when it already fits. */
internal fun labelFitFactor(textWidth: Float, boxWidth: Int): Float =
    if (textWidth <= boxWidth || textWidth <= 0f || boxWidth <= 0) 1f else boxWidth / textWidth * 0.98f

/** V2 bottom bar (board 2a, five equal columns since #286): 2px rule on top, line icon + uppercase label, ink stroke over the active tab. */
@Composable
fun BottomBar(current: Destination.Tab, onSelect: (Destination.Tab) -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxWidth().background(colors.background)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(colors.ink))
        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            for (item in TabItems) {
                val active = item.tab == current
                val color = if (active) colors.ink else colors.support
                Column(
                    Modifier.weight(1f)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item.tab) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (active) colors.ink else colors.background))
                    LineIcon(item.icon, color, Modifier.padding(top = 8.dp), size = 24.dp)
                    // Shrinks to fit its column: with the system font at 1.3x COLECIONÁVEIS was cut at the right edge (#642).
                    var fit by remember(item.label) { mutableFloatStateOf(1f) }
                    Text(
                        stringResource(item.label).uppercase(),
                        style = ChessTier.type.action.copy(color = color, fontSize = 9.sp * fit, letterSpacing = 0.2.sp, textAlign = TextAlign.Center),
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { fit = (fit * labelFitFactor(it.multiParagraph.maxIntrinsicWidth, it.size.width)).coerceAtLeast(MIN_LABEL_FIT) },
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp),
                    )
                }
            }
        }
    }
}
