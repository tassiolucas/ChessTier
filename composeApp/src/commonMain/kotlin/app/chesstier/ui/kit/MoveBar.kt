package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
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

/** `|<  <  [ 1. e4 e5 2. Cf3 ... ]  >  >|`. The current move is filled with ink and scrolled into view. */
@Composable
fun MoveBar(
    moves: List<String>,
    currentPly: Int,
    onNavigate: (ply: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = MoveBarNavigation(moves.size, currentPly)
    val colors = ChessTier.colors
    Row(
        modifier.fillMaxWidth().height(MIN_TOUCH_TARGET + 4.dp).hairline(colors.ink),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavArrow(LineIconKind.First, nav.canGoBack) { onNavigate(nav.first) }
        NavArrow(LineIconKind.Back, nav.canGoBack) { onNavigate(nav.previous) }
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
        MoveList(moves, currentPly, onNavigate, Modifier.weight(1f))
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
        NavArrow(LineIconKind.Next, nav.canGoForward) { onNavigate(nav.next) }
        NavArrow(LineIconKind.Last, nav.canGoForward) { onNavigate(nav.last) }
    }
}

@Composable
private fun NavArrow(icon: LineIconKind, enabled: Boolean, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Box(
        Modifier.width(MIN_TOUCH_TARGET).fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, if (enabled) colors.ink else colors.support.copy(alpha = DISABLED_ALPHA), size = 22.dp)
    }
}

@Composable
private fun MoveList(moves: List<String>, currentPly: Int, onNavigate: (Int) -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    if (moves.isEmpty()) {
        Box(modifier.fillMaxHeight().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                stringResource(Res.string.move_bar_empty),
                style = ChessTier.type.speech.copy(fontStyle = FontStyle.Italic),
                color = colors.support,
            )
        }
        return
    }
    val scroll = rememberScrollState()
    val offsets = remember { mutableStateMapOf<Int, Int>() }
    val target = offsets[currentPly - 1]
    LaunchedEffect(currentPly, moves.size, target) {
        scroll.scrollTo(if (currentPly == 0) 0 else target ?: return@LaunchedEffect)
    }
    Row(
        modifier.fillMaxHeight().horizontalScroll(scroll).padding(horizontal = 8.dp),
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
                Modifier.onGloballyPositioned { offsets[index] = it.positionInParent().x.toInt() }
                    .height(MIN_TOUCH_TARGET)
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
