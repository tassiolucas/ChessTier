package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Full-screen presentation video of a tutor (#283). Seam for the native players (Media3 on Android, AVPlayer on iOS):
 * until one is plugged in, every platform reports [onUnavailable] and the app goes on to the presentation.
 */
@Composable
fun IntroVideoPlayer(onFinished: () -> Unit, onUnavailable: () -> Unit) {
    LaunchedEffect(Unit) { onUnavailable() }
}
