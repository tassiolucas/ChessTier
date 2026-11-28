package app.chesstier.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Test hook (#519): when set, every board reports its [LayoutCoordinates] after each layout, so a test can prove the board never moves between the states of one screen. `null` in the app, where it costs nothing.
 */
internal val LocalBoardProbe = compositionLocalOf<((LayoutCoordinates) -> Unit)?> { null }

internal fun Modifier.reportBoardBounds(): Modifier = composed {
    val probe = LocalBoardProbe.current
    if (probe == null) this else onGloballyPositioned { probe(it) }
}

/**
 * The board's real position and size in the root: unclipped by any scroll parent, and read NOW. A `graphicsLayer` translation (a card sliding in) moves
 * the board without a new layout, so a rect captured in the callback goes stale; a test reads this after its last frame.
 */
internal fun LayoutCoordinates.boardRect(): Rect = Rect(positionInRoot(), Size(size.width.toFloat(), size.height.toFloat()))
