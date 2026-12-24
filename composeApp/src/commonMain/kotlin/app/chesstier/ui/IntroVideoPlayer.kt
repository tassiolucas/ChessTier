package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.delay
import app.chesstier.lessons.SeekRequest
import app.chesstier.resources.intro_video_skip
import app.chesstier.resources.intro_video_error
import app.chesstier.resources.intro_video_loading
import androidx.compose.material3.CircularProgressIndicator
import app.chesstier.resources.intro_video_seek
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.lessons.IntroVideoPlayback
import app.chesstier.lessons.IntroVideoSource
import app.chesstier.resources.Res
import app.chesstier.resources.intro_video_pause
import app.chesstier.resources.intro_video_play
import org.jetbrains.compose.resources.stringResource

private const val CONTROLS_IDLE_MS = 3_000L
private val SCRIM = Color.Black.copy(alpha = 0.45f)
private val STATUS_VEIL = Color.Black.copy(alpha = 0.82f)

/** Test tag of the dark veil behind the loading/error message of the intro video. */
internal const val INTRO_VIDEO_VEIL_TAG = "intro-video-veil"

/**
 * Full-screen presentation video of a tutor (#283, #363). The controls stay hidden; a tap on the screen shows them
 * (a transparent "Pular", the seek bar and the pause button) and hides them again, also after a few idle seconds
 * while the film plays. [volume] follows the voice setting; [onFinished] fires when the film ends or is skipped;
 * [onUnavailable] when the platform has no player or the file cannot be played.
 */
@Composable
fun IntroVideoPlayer(
    source: IntroVideoSource,
    volume: Float,
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
    downloadProgress: Float = 0f,
    downloadFailed: Boolean = false,
) {
    var playback by remember { mutableStateOf(IntroVideoPlayback()) }
    LaunchedEffect(downloadProgress) { playback = playback.downloading(downloadProgress) }
    // No file and the download gave up (offline, wrong checksum): the error state with "Pular".
    LaunchedEffect(downloadFailed, source) { if (downloadFailed && source == IntroVideoSource.Pending) playback = playback.failed() }
    // Any touch on a control restarts the idle timer.
    var interactions by remember { mutableStateOf(0) }
    LaunchedEffect(playback.controlsVisible, playback.paused, interactions) {
        if (playback.controlsVisible && !playback.paused) {
            delay(CONTROLS_IDLE_MS)
            playback = playback.hideControls()
        }
    }
    val finish = { playback = playback.finish(); onFinished() }
    Box(
        modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { playback = playback.tap() },
        contentAlignment = Alignment.Center,
    ) {
        // The film is only in the R2 pack: it streams from its url at once (AC-VID-09) or plays the cached file.
        if (source !is IntroVideoSource.Pending) NativeIntroVideo(
            source = source,
            volume = volume,
            paused = playback.paused,
            seek = playback.seek,
            onProgress = { position, duration -> playback = playback.progress(position, duration) },
            onFirstFrame = { playback = playback.firstFrameShown() },
            onBuffering = { playback = playback.buffering(it) },
            onFinished = finish,
            onUnavailable = { playback = playback.failed() },
            modifier = Modifier.fillMaxSize(),
        )
        // Until the first frame is on screen: a loading state (or the error) with "Pular", never a mute black screen (#476).
        if (playback.showsLoading || playback.showsError) {
            Status(playback)
            SkipButton(onClick = if (playback.showsError) onUnavailable else finish)
        }
        if (playback.showsRebuffering) CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
        if (playback.controlsVisible && !playback.showsLoading && !playback.showsError) {
            Controls(
                playback = playback,
                onSkip = finish,
                onTogglePause = { interactions++; playback = playback.togglePause() },
                onSeek = { interactions++; playback = playback.seekTo(it) },
            )
        }
    }
}

@Composable
private fun BoxScope.Controls(playback: IntroVideoPlayback, onSkip: () -> Unit, onTogglePause: () -> Unit, onSeek: (Float) -> Unit) {
    SkipButton(onSkip)
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(SCRIM).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SeekBar(playback.fraction, onSeek)
        val description = stringResource(if (playback.paused) Res.string.intro_video_play else Res.string.intro_video_pause)
        Canvas(
            Modifier.size(56.dp).clip(CircleShape).semantics { contentDescription = description }
                .clickable(onClickLabel = description, onClick = onTogglePause),
        ) {
            if (playback.paused) {
                val triangle = Path().apply {
                    moveTo(size.width * 0.38f, size.height * 0.28f)
                    lineTo(size.width * 0.38f, size.height * 0.72f)
                    lineTo(size.width * 0.74f, size.height * 0.5f)
                    close()
                }
                drawPath(triangle, Color.White)
            } else {
                val bar = Size(size.width * 0.1f, size.height * 0.44f)
                drawRect(Color.White, Offset(size.width * 0.35f, size.height * 0.28f), bar)
                drawRect(Color.White, Offset(size.width * 0.55f, size.height * 0.28f), bar)
            }
        }
    }
}

@Composable
private fun BoxScope.SkipButton(onClick: () -> Unit) {
    val skip = stringResource(Res.string.intro_video_skip)
    Text(
        skip,
        color = Color.White,
        modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
            .clip(RoundedCornerShape(50)).background(SCRIM)
            .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(onClickLabel = skip, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

@Composable
internal fun BoxScope.Status(playback: IntroVideoPlayback) {
    // AC-VID-11 (#994): a dark veil behind the text, so the message stays legible over the last colourful frame.
    Box(Modifier.matchParentSize().testTag(INTRO_VIDEO_VEIL_TAG).background(STATUS_VEIL))
    Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (playback.showsLoading) {
            if (playback.downloadFraction > 0f) CircularProgressIndicator(progress = { playback.downloadFraction }, color = Color.White)
            else CircularProgressIndicator(color = Color.White)
        }
        Text(
            stringResource(if (playback.showsError) Res.string.intro_video_error else Res.string.intro_video_loading),
            color = Color.White,
        )
    }
}

/** Thin bar with a thumb: a tap or a drag anywhere on it asks to seek to that fraction of the film. */
@Composable
private fun SeekBar(fraction: Float, onSeek: (Float) -> Unit) {
    val description = stringResource(Res.string.intro_video_seek)
    var width by remember { mutableStateOf(1) }
    Canvas(
        Modifier.fillMaxWidth().height(32.dp).semantics { contentDescription = description }
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { onSeek(it.x / width) } }
            .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume(); onSeek(change.position.x / width) } },
    ) {
        val y = size.height / 2
        drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx())
        drawLine(Color.White, Offset(0f, y), Offset(size.width * fraction, y), strokeWidth = 4.dp.toPx())
        drawCircle(Color.White, 8.dp.toPx(), Offset(size.width * fraction, y))
    }
}

/**
 * The platform's native player (Media3 on Android, AVPlayer on iOS); the desktop has none and reports unavailable.
 * [seek] moves the film when its id changes; [onProgress] reports position and length in ms.
 */
@Composable
expect fun NativeIntroVideo(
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
)
