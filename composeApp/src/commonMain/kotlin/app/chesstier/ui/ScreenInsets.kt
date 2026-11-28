package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Sides of [WindowInsets.safeDrawing] a destination must stay clear of (#475, edge-to-edge since target 36):
 * cutout and status bar always, the gesture bar / keyboard only when the bottom bar is not there to absorb it.
 * Immersive destinations (full-screen video) draw behind the bars and handle insets themselves.
 */
internal fun screenInsetSides(immersive: Boolean, showsBottomBar: Boolean): WindowInsetsSides? = when {
    immersive -> null
    showsBottomBar -> WindowInsetsSides.Horizontal + WindowInsetsSides.Top
    else -> WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical
}

/** Hosts one destination clear of the system bars; [insets] is injectable so tests can simulate bars. */
@Composable
fun ScreenInsetsFrame(
    immersive: Boolean,
    showsBottomBar: Boolean,
    modifier: Modifier = Modifier,
    insets: WindowInsets = WindowInsets.safeDrawing,
    content: @Composable () -> Unit,
) {
    val sides = screenInsetSides(immersive, showsBottomBar)
    Box(if (sides == null) modifier else modifier.windowInsetsPadding(insets.only(sides))) { content() }
}
