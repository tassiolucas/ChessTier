package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** State of the intro video file while the screen resolves it from the asset cache (#311). */
sealed interface IntroVideoFile {
    data object Loading : IntroVideoFile
    data object Missing : IntroVideoFile
    data class Ready(val path: String) : IntroVideoFile
}

/**
 * Full-screen presentation video of a tutor (#283). Seam for the native players (Media3 on Android, AVPlayer on iOS):
 * [path] is the verified local file; until a player is plugged in, every platform reports [onUnavailable] and the app goes on to the presentation.
 */
@Composable
fun IntroVideoPlayer(path: String, onFinished: () -> Unit, onUnavailable: () -> Unit) {
    LaunchedEffect(Unit) { onUnavailable() }
}
