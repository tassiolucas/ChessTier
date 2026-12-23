package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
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

/** Test tag of the dot on the Colecionáveis tab (AC-TRE-31). */
const val COLLECTIBLES_NEW_DOT_TAG = "collectibles-new-dot"

private const val MIN_LABEL_FIT = 0.5f
private val LABEL_SIDE_PADDING = 2.dp

/** Factor (<= 1) that makes a label of natural width [textWidth] fit a column of [boxWidth] pixels; 1 when it already fits. */
internal fun labelFitFactor(textWidth: Float, boxWidth: Int): Float =
    if (textWidth <= boxWidth || textWidth <= 0f || boxWidth <= 0) 1f else boxWidth / textWidth * 0.96f

/**
 * One tab label, shrunk before drawing so it fits its column (#642). The natural width is measured up front with a
 * [TextMeasurer] at the real density and font scale; no layout-feedback loop, so it does not depend on what
 * `onTextLayout` reports for a `softWrap = false` text (the previous attempt still cut COLECIONÁVEIS on a device).
 */
@Composable
private fun FitLabel(text: String, color: Color) {
    val measurer = rememberTextMeasurer()
    val base = ChessTier.type.action.copy(color = color, fontSize = 9.sp, letterSpacing = 0.2.sp, textAlign = TextAlign.Center)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp)) {
        val available = (constraints.maxWidth - with(LocalDensity.current) { (LABEL_SIDE_PADDING * 2).toPx() }).toInt()
        val natural = measurer.measure(text, base, maxLines = 1, softWrap = false).size.width
        val factor = labelFitFactor(natural.toFloat(), available).coerceAtLeast(MIN_LABEL_FIT)
        Text(
            text,
            style = base.copy(fontSize = base.fontSize * factor),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The "novo" dot of the Colecionáveis tab: not interactive, so the accent is allowed here (own function, see NoAccentClickableTest). */
@Composable
private fun NewDot(modifier: Modifier) {
    Box(modifier.size(8.dp).clip(CircleShape).background(ChessTier.colors.accent).testTag(COLLECTIBLES_NEW_DOT_TAG))
}

/** V2 bottom bar (board 2a, five equal columns since #286): 2px rule on top, line icon + uppercase label, ink stroke over the active tab. */
@Composable
fun BottomBar(
    current: Destination.Tab,
    onSelect: (Destination.Tab) -> Unit,
    modifier: Modifier = Modifier,
    insets: WindowInsets = WindowInsets.navigationBars,
    /** AC-TRE-31: um ponto na aba Colecionáveis quando há item novo do baú. */
    collectiblesNew: Boolean = false,
) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxWidth().background(colors.background)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(colors.ink))
        Row(Modifier.fillMaxWidth().windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            for (item in TabItems) {
                val active = item.tab == current
                val color = if (active) colors.ink else colors.support
                Column(
                    Modifier.weight(1f)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item.tab) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (active) colors.ink else colors.background))
                    Box(Modifier.padding(top = 8.dp)) {
                        LineIcon(item.icon, color, Modifier, size = 24.dp)
                        if (collectiblesNew && item.tab == Destination.Collectibles) {
                            NewDot(Modifier.align(Alignment.TopEnd))
                        }
                    }
                    FitLabel(stringResource(item.label).uppercase(), color)
                }
            }
        }
    }
}
