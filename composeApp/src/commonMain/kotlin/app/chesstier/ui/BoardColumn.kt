package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Share of the width the board may take in landscape; the rest is the controls panel (#570). */
private const val BOARD_MAX_WIDTH_SHARE = 0.62f
private val LANDSCAPE_GAP = 16.dp
/** Room under the last control of the landscape panel, so a button (and its offset shadow) is never flush with the screen edge (#660). */
private val LANDSCAPE_FOOT = 16.dp

private object BoardTag : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = BoardTag
}

/**
 * Lets a board buried in nested, animated content (the training cards) be drawn beside the controls in landscape (#570):
 * the board registers itself here and draws nothing in place; [BoardColumn] draws it as the square on the left.
 */
class BoardPortal {
    var content by mutableStateOf<(@Composable (Modifier) -> Unit)?>(null)
}

/** True inside the landscape layout of a [BoardColumn]: the panel scrolls as a whole, so nothing in it needs its own fixed height or inner scroll (#648). */
val LocalBoardLandscape = compositionLocalOf { false }

/** Null in portrait and outside a [BoardColumn]: boards then draw in place. */
val LocalBoardPortal = compositionLocalOf<BoardPortal?> { null }

/** Marks the board child of a [BoardColumn]. Portrait: full width. Landscape: the square beside the controls. */
class BoardColumnScope internal constructor(private val landscape: Boolean) {
    fun Modifier.board(): Modifier = if (landscape) this.then(BoardTag) else this.fillMaxWidth()
}

/**
 * Column of every screen with a board (#570). Portrait: a scrolling column, the board at full width.
 * Landscape (wider than tall): the board is a square as tall as the viewport (never taller) on the left, and
 * every other child stacks in a panel beside it that scrolls on its own. Mark the board child with `Modifier.board()`.
 */
@Composable
fun BoardColumn(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    scroll: ScrollState = rememberScrollState(),
    /** Pinned above/below the scrolling content in portrait; first/last of the controls panel in landscape. */
    top: @Composable () -> Unit = {},
    bottom: @Composable () -> Unit = {},
    content: @Composable BoardColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val scope = BoardColumnScope(landscape)
        if (!landscape) {
            Column(Modifier.fillMaxSize()) {
                top()
                Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(spacing)) { scope.content() }
                bottom()
            }
        } else {
            val viewportH = constraints.maxHeight
            val viewportW = constraints.maxWidth
            val gap = with(LocalDensity.current) { LANDSCAPE_GAP.roundToPx() }
            val space = with(LocalDensity.current) { spacing.roundToPx() }
            val foot = with(LocalDensity.current) { LANDSCAPE_FOOT.roundToPx() }
            val side = minOf(viewportH, (viewportW * BOARD_MAX_WIDTH_SHARE).toInt())
            // The scroll moves the whole layout; the board is placed back by the scroll offset, so only the panel moves.
            val portal = remember { BoardPortal() }
            val body: @Composable () -> Unit = {
                CompositionLocalProvider(LocalBoardPortal provides portal, LocalBoardLandscape provides true) {
                    portal.content?.let { drawn -> Box(with(scope) { Modifier.board() }) { drawn(Modifier.fillMaxSize()) } }
                    top()
                    scope.content()
                    bottom()
                }
            }
            Layout(content = body, modifier = Modifier.width(maxWidth).verticalScroll(scroll)) { measurables, _ ->
                val boardM = measurables.firstOrNull { it.parentData === BoardTag }
                // No board in this state (e.g. a multiple-choice exercise): the panel takes the whole width.
                val panelX = if (boardM == null) 0 else side + gap
                val panelW = viewportW - panelX
                val rest = measurables.filter { it !== boardM }
                val loose = Constraints(maxWidth = panelW)
                val placeables = rest.map { it.measure(loose) }
                val boardP = boardM?.measure(Constraints.fixed(side, side))
                val panelH = placeables.sumOf { it.height } + space * (placeables.size - 1).coerceAtLeast(0) + foot
                val height = maxOf(viewportH, panelH)
                layout(viewportW, height) {
                    val offset = scroll.value
                    boardP?.place(0, offset + (viewportH - side) / 2)
                    var y = 0
                    placeables.forEach { it.place(panelX, y); y += it.height + space }
                }
            }
        }
    }
}
