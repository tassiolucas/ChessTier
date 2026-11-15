package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.lessons.IntroVideoPlayback
import app.chesstier.lessons.IntroVideoSource
import app.chesstier.resources.Res
import app.chesstier.resources.intro_video_pause
import app.chesstier.resources.intro_video_play
import org.jetbrains.compose.resources.stringResource

/** State of the intro video file while the screen resolves it from the asset cache (#311). */
sealed interface IntroVideoFile {
    data object Loading : IntroVideoFile
    data object Missing : IntroVideoFile
    data class Ready(val path: String) : IntroVideoFile
}

/**
 * Full-screen presentation video of a tutor (#283). A tap on the screen pauses and resumes it (the pause mark shows while
 * paused). [volume] follows the voice setting; [onFinished] fires when the film ends; [onUnavailable] when the platform
 * has no player or the file cannot be played.
 */
@Composable
fun IntroVideoPlayer(
    source: IntroVideoSource,
    volume: Float,
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var playback by remember { mutableStateOf(IntroVideoPlayback()) }
    val description = stringResource(if (playback.paused) Res.string.intro_video_play else Res.string.intro_video_pause)
    Box(
        modifier.fillMaxSize().background(Color.Black)
            .semantics { contentDescription = description }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { playback = playback.tap() },
        contentAlignment = Alignment.Center,
    ) {
        NativeIntroVideo(
            source = source,
            volume = volume,
            paused = playback.paused,
            onFinished = { playback = playback.finish(); onFinished() },
            onUnavailable = onUnavailable,
            modifier = Modifier.fillMaxSize(),
        )
        if (playback.paused) {
            Canvas(Modifier.size(72.dp)) {
                drawCircle(Color.Black.copy(alpha = 0.55f))
                val triangle = Path().apply {
                    moveTo(size.width * 0.38f, size.height * 0.28f)
                    lineTo(size.width * 0.38f, size.height * 0.72f)
                    lineTo(size.width * 0.74f, size.height * 0.5f)
                    close()
                }
                drawPath(triangle, Color.White)
            }
        }
    }
}

/** The platform's native player (Media3 on Android, AVPlayer on iOS); the desktop has none and reports unavailable. */
@Composable
expect fun NativeIntroVideo(
    source: IntroVideoSource,
    volume: Float,
    paused: Boolean,
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier,
)
