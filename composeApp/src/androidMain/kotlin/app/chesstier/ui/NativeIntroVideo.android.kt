package app.chesstier.ui

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.media3.common.VideoSize
import app.chesstier.lessons.coverScale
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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import app.chesstier.lessons.IntroVideoBuffer
import android.view.TextureView
import app.chesstier.lessons.IntroVideoSource
import app.chesstier.lessons.SeekRequest
import kotlinx.coroutines.delay
import java.io.File

private const val TAG = "IntroVideo"
private const val PROGRESS_POLL_MS = 250L

/** A cached file or the R2 stream (AC-VID-09) is playable; [IntroVideoSource.Pending] has no Uri. */
internal fun IntroVideoSource.toUri(): Uri? = when (this) {
    IntroVideoSource.Pending -> null
    is IntroVideoSource.LocalFile -> Uri.fromFile(File(path))
    is IntroVideoSource.Remote -> Uri.parse(url)
}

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
    val context = LocalContext.current
    val opened = remember { SystemClock.elapsedRealtime() }
    val player = remember { ExoPlayer.Builder(context)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(IntroVideoBuffer.MIN_BUFFER_MS, IntroVideoBuffer.MAX_BUFFER_MS, IntroVideoBuffer.START_MS, IntroVideoBuffer.REBUFFER_MS)
                    .build(),
            )
            .build() }
    val firstFrame by rememberUpdatedState(onFirstFrame)
    val buffering by rememberUpdatedState(onBuffering)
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
                buffering(state == Player.STATE_BUFFERING)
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
    // Cover fit (#638). The previous attempts sized the PlayerView/SurfaceView larger than the screen (requiredSize or
    // RESIZE_MODE_ZOOM) and, on a 9:20 screen, left a black band on the right with the picture shifted left: a view
    // bigger than its parent is not centered reliably and a SurfaceView ignores the clip. Here the TextureView is exactly
    // the size of the box (the player stretches the frame into it) and a centered scale puts the aspect back and crops
    // the overflow evenly, so the view never leaves its parent's bounds.
    BoxWithConstraints(modifier.clipToBounds()) {
        val w = with(LocalDensity.current) { maxWidth.roundToPx() }
        val h = with(LocalDensity.current) { maxHeight.roundToPx() }
        val scale = coverScale(w, h, videoSize.width * videoSize.pixelWidthHeightRatio, videoSize.height.toFloat())
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
            update = { view ->
                // The default pivot of a View is its center, which is what the crop needs.
                view.scaleX = scale.x
                view.scaleY = scale.y
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
