package app.chesstier.ui

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.media3.common.VideoSize
import app.chesstier.lessons.coverSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.chesstier.lessons.IntroVideoSource
import app.chesstier.lessons.SeekRequest
import kotlinx.coroutines.delay
import java.io.File

private const val TAG = "IntroVideo"
private const val PROGRESS_POLL_MS = 250L

/** Only a downloaded file is playable; [IntroVideoSource.Pending] has no Uri. */
internal fun IntroVideoSource.toUri(): Uri? = when (this) {
    IntroVideoSource.Pending -> null
    is IntroVideoSource.LocalFile -> Uri.fromFile(File(path))
}

@Composable
actual fun NativeIntroVideo(
    source: IntroVideoSource,
    volume: Float,
    paused: Boolean,
    seek: SeekRequest?,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onFirstFrame: () -> Unit,
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val opened = remember { SystemClock.elapsedRealtime() }
    val player = remember { ExoPlayer.Builder(context).build() }
    val firstFrame by rememberUpdatedState(onFirstFrame)
    val finished by rememberUpdatedState(onFinished)
    val unavailable by rememberUpdatedState(onUnavailable)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val progress by rememberUpdatedState(onProgress)
    val wantsPlaying by rememberUpdatedState(!paused)
    var videoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }

    DisposableEffect(player, lifecycle) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                Log.i(TAG, "state=$state at ${SystemClock.elapsedRealtime() - opened}ms source=$source")
                if (state == Player.STATE_ENDED) finished()
            }

            override fun onVideoSizeChanged(size: VideoSize) { videoSize = size }

            override fun onRenderedFirstFrame() {
                Log.i(TAG, "first frame at ${SystemClock.elapsedRealtime() - opened}ms")
                firstFrame()
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "player error ${error.errorCodeName}", error)
                unavailable()
            }
        }
        // Leaving the app pauses the film; coming back resumes it unless the player had paused it.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.playWhenReady = false
                Lifecycle.Event.ON_START -> player.playWhenReady = wantsPlaying
                else -> Unit
            }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(source) {
        val uri = source.toUri() ?: return@LaunchedEffect
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
    }
    LaunchedEffect(paused) { player.playWhenReady = !paused }
    LaunchedEffect(volume) { player.volume = volume }
    LaunchedEffect(seek) { seek?.let { player.seekTo(it.positionMs) } }
    LaunchedEffect(player) {
        while (true) {
            val duration = player.duration.coerceAtLeast(0L) // C.TIME_UNSET is negative until the film is prepared
            progress(player.currentPosition.coerceIn(0L, duration.coerceAtLeast(player.currentPosition)), duration)
            delay(PROGRESS_POLL_MS)
        }
    }
    // Cover fit done here (#638): the video is sized to cover the box and centered, the overflow is clipped. Relying on
    // RESIZE_MODE_ZOOM alone left a black band on the right on 9:20 screens.
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.roundToPx() }
        val h = with(density) { maxHeight.roundToPx() }
        val cover = coverSize(w, h, videoSize.width * videoSize.pixelWidthHeightRatio, videoSize.height.toFloat())
        AndroidView(
            factory = { PlayerView(it).apply {
                useController = false
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT) // the loading state shows through, not a black shutter
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL // the box already has the cover size
                this.player = player
            } },
            modifier = Modifier.requiredSize(with(density) { cover.width.toDp() }, with(density) { cover.height.toDp() }),
        )
    }
}
