package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import app.chesstier.lessons.IntroVideoSource
import app.chesstier.lessons.SeekRequest

@Composable
actual fun NativeIntroVideo(
    source: IntroVideoSource,
    volume: Float,
    paused: Boolean,
    seek: SeekRequest?,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onFirstFrame: () -> Unit,
    onBuffering: (Boolean) -> Unit,
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier,
) {
    // The desktop has no player: skip straight to the presentation.
    LaunchedEffect(Unit) { onUnavailable() }
}
