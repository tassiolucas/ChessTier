package app.chesstier.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Test hook (#519): when set, every board reports its bounds in the root after each layout, so a test can prove the board
 * never moves between the states of one screen. `null` in the app, where it costs nothing.
 */
internal val LocalBoardProbe = compositionLocalOf<((Rect) -> Unit)?> { null }

internal fun Modifier.reportBoardBounds(): Modifier = composed {
    val probe = LocalBoardProbe.current
    if (probe == null) this else onGloballyPositioned { probe(it.boundsInRoot()) }
}
