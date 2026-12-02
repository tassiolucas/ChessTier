package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline

/**
 * Design-system bottom sheet (AC-JOG-13): a scrim over the screen and a paper surface glued to the bottom edge, hairline on top, no rounded corners.
 * Drawn inside the screen (not a window popup), so it renders the same in the screenshot gate. Tapping the scrim calls [onDismiss].
 * The content scrolls once it passes [maxHeightFraction] of the available height, so it never hides under the status bar in landscape.
 */
@Composable
fun DsBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeightFraction: Float = 0.92f,
    content: @Composable (landscape: Boolean) -> Unit,
) {
    val colors = ChessTier.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val sheetMax = maxHeight * maxHeightFraction
        // Tap-outside dismiss, without semantics: the screen behind is inert, and a labelled scrim would count as a fixed button over it in the print gate.
        val scrim = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { onDismiss() } }
        androidx.compose.foundation.layout.Box(scrim)
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = sheetMax)
                .background(colors.background).hairline(colors.ink)
                // swallow taps on the surface so they never reach the scrim
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState()).padding(horizontal = 17.dp, vertical = 16.dp),
        ) { content(landscape) }
    }
}
