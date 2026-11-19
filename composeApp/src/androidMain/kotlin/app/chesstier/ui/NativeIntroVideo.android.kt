package app.chesstier.ui

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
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

/** Compose resources are packed as APK assets under this folder (see the composeResources/files source set). */
private const val BUNDLED_ASSET = "asset:///composeResources/app.chesstier.resources/files/sarah_intro.mp4"

private const val TAG = "IntroVideo"
private const val PROGRESS_POLL_MS = 250L

internal fun IntroVideoSource.toUri(): Uri = when (this) {
    IntroVideoSource.Bundled -> Uri.parse(BUNDLED_ASSET)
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

    DisposableEffect(player, lifecycle) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                Log.i(TAG, "state=$state at ${SystemClock.elapsedRealtime() - opened}ms source=$source")
                if (state == Player.STATE_ENDED) finished()
            }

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
        player.setMediaItem(MediaItem.fromUri(source.toUri()))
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
    AndroidView(
        factory = { PlayerView(it).apply {
            useController = false
            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT) // the loading state shows through, not a black shutter
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM // fill the screen, crop the edges: no black bands
            this.player = player
        } },
        modifier = modifier,
    )
}
