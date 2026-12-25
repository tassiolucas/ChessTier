package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.resources.Res
import app.chesstier.resources.move_bar_empty
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.stringResource

/**
 * Navigation rules of the move bar. [currentPly] is the number of moves already played on the
 * board (0 = start position, [moveCount] = latest position).
 */
data class MoveBarNavigation(val moveCount: Int, val currentPly: Int) {
    init {
        require(moveCount >= 0) { "moveCount must not be negative" }
        require(currentPly in 0..moveCount) { "currentPly $currentPly out of 0..$moveCount" }
    }

    val canGoBack: Boolean get() = currentPly > 0
    val canGoForward: Boolean get() = currentPly < moveCount
    val first: Int get() = 0
    val previous: Int get() = (currentPly - 1).coerceAtLeast(0)
    val next: Int get() = (currentPly + 1).coerceAtMost(moveCount)
    val last: Int get() = moveCount
}

private const val DISABLED_ALPHA = 0.4f
internal val MOVE_BAR_EDGE_FADE = 16.dp

/**
 * Narrowest strip of moves that still shows a long move ("exd8=D#") whole between the two edge fades. A bar that leaves
 * less than this (landscape panel: the strip was 54 dp wide) gives up "first" and "last" for it: "previous" and "next" stay.
 */
private val MIN_STRIP = 120.dp

/** `|<  <  [ 1. e4 e5 2. Cf3 ... ]  >  >|`. The current move is filled with ink and scrolled into view. */
@Composable
fun MoveBar(
    moves: List<String>,
    currentPly: Int,
    onNavigate: (ply: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Where the arrows go from: the destination of a jump in progress (#773), so fast taps add up; [currentPly] only lags behind it while the board walks. */
    anchorPly: Int = currentPly,
) {
    val nav = MoveBarNavigation(moves.size, anchorPly)
    val colors = ChessTier.colors
    BoxWithConstraints(modifier) {
        // Two dividers of 1 dp, and four arrows (or two) of the touch target each.
        // The names grow with the font size, so the strip that fits them does too.
        val withEnds = maxWidth - MIN_TOUCH_TARGET * 4 - 2.dp >= MIN_STRIP * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Row(
            Modifier.fillMaxWidth().height(MIN_TOUCH_TARGET + 4.dp).hairline(colors.ink).testTag("move-bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (withEnds) NavArrow(LineIconKind.First, "move-first", nav.canGoBack) { onNavigate(nav.first) }
            NavArrow(LineIconKind.Back, "move-prev", nav.canGoBack) { onNavigate(nav.previous) }
            Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
            MoveList(moves, currentPly, onNavigate, Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
            NavArrow(LineIconKind.Next, "move-next", nav.canGoForward) { onNavigate(nav.next) }
            if (withEnds) NavArrow(LineIconKind.Last, "move-last", nav.canGoForward) { onNavigate(nav.last) }
        }
    }
}

@Composable
private fun NavArrow(icon: LineIconKind, tag: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Box(
        Modifier.width(MIN_TOUCH_TARGET).fillMaxHeight().testTag(tag).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, if (enabled) colors.ink else colors.support.copy(alpha = DISABLED_ALPHA), size = 22.dp)
    }
}

@Composable
private fun MoveList(moves: List<String>, currentPly: Int, onNavigate: (Int) -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    if (moves.isEmpty()) {
        Box(modifier.fillMaxHeight().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
            // One line, never two: the bar has a fixed height (#570: it was cut at font 1.3x in landscape).
            Text(
                stringResource(Res.string.move_bar_empty),
                style = ChessTier.type.speech.copy(fontStyle = FontStyle.Italic, fontSize = 14.sp),
                color = colors.support,
                maxLines = 1,
                softWrap = false,
            )
        }
        return
    }
    val scroll = rememberScrollState()
    val offsets = remember { mutableStateMapOf<Int, Int>() }
    val widths = remember { mutableStateMapOf<Int, Int>() }
    var viewport by remember { mutableIntStateOf(0) }
    val chipX = offsets[currentPly - 1]
    val chipWidth = widths[currentPly - 1]
    LaunchedEffect(currentPly, moves.size, chipX, chipWidth, viewport) {
        // The current move goes to the middle of the strip, so it is whole and clear of the edge fades; the ends of the list clamp it.
        scroll.scrollTo(if (currentPly == 0) 0 else (chipX ?: return@LaunchedEffect) - (viewport - (chipWidth ?: return@LaunchedEffect)) / 2)
    }
    val fade = colors.background
    Row(
        modifier.fillMaxHeight().onSizeChanged { viewport = it.width }
            // A move cut by the edge of the bar fades out instead of showing a fragment (#570).
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val w = MOVE_BAR_EDGE_FADE.toPx()
                if (scroll.canScrollBackward) drawRect(Brush.horizontalGradient(listOf(fade, Color.Transparent), 0f, w), size = androidx.compose.ui.geometry.Size(w, size.height))
                if (scroll.canScrollForward) drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, fade), size.width - w, size.width),
                    topLeft = androidx.compose.ui.geometry.Offset(size.width - w, 0f), size = androidx.compose.ui.geometry.Size(w, size.height),
                )
            }
            .horizontalScroll(scroll).padding(horizontal = 8.dp).testTag("move-list"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        moves.forEachIndexed { index, san ->
            if (index % 2 == 0) {
                Text(
                    "${index / 2 + 1}.",
                    style = ChessTier.type.action.copy(fontSize = 14.sp),
                    color = colors.support,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                )
            }
            val current = index == currentPly - 1
            Box(
                Modifier.testTag("move-chip-$index").onGloballyPositioned { offsets[index] = it.positionInParent().x.toInt(); widths[index] = it.size.width }
                    .defaultMinSize(minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET) // AC-LAY-01: short moves ("e4") were 31dp wide
                    .clickable(role = Role.Button) { onNavigate(index + 1) }
                    .background(if (current) colors.ink else Color.Transparent)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(san, style = ChessTier.type.action, color = if (current) colors.background else colors.ink, softWrap = false)
            }
        }
    }
}
