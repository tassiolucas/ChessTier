package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import app.chesstier.lessons.IntroVideoSource
import app.chesstier.lessons.SeekRequest
import kotlinx.coroutines.delay
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.seekToTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.volume
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.QuartzCore.CATransaction
import platform.QuartzCore.kCATransactionDisableActions
import platform.UIKit.UIView

/** Compose resources are copied into the app bundle under this folder. */
private const val BUNDLED_PATH = "compose-resources/composeResources/app.chesstier.resources/files/sarah_intro.mp4"

private const val PROGRESS_POLL_MS = 250L
private const val MS_PER_SECOND = 1000.0
private const val PREFERRED_TIMESCALE = 600

private fun IntroVideoSource.toUrl(): NSURL? {
    val path = when (this) {
        IntroVideoSource.Bundled -> NSBundle.mainBundle.resourcePath?.let { "$it/$BUNDLED_PATH" }
        is IntroVideoSource.LocalFile -> path
    }
    return path?.takeIf { NSFileManager.defaultManager.fileExistsAtPath(it) }?.let { NSURL.fileURLWithPath(it) }
}

@OptIn(ExperimentalForeignApi::class)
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
    val url = remember(source) { source.toUrl() }
    val finished = rememberUpdatedState(onFinished)
    val unavailable = rememberUpdatedState(onUnavailable)
    val firstFrame = rememberUpdatedState(onFirstFrame)
    val progress = rememberUpdatedState(onProgress)
    if (url == null) {
        LaunchedEffect(Unit) { unavailable.value() }
        return
    }
    val player = remember(url) { AVPlayer(playerItem = AVPlayerItem(uRL = url)) }
    val layer = remember(player) { AVPlayerLayer.playerLayerWithPlayer(player).apply { videoGravity = AVLayerVideoGravityResizeAspect } }
    DisposableEffect(player) {
        val token = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVPlayerItemDidPlayToEndTimeNotification,
            `object` = player.currentItem,
            queue = NSOperationQueue.mainQueue,
        ) { _ -> finished.value() }
        onDispose {
            NSNotificationCenter.defaultCenter.removeObserver(token)
            player.pause()
        }
    }
    LaunchedEffect(volume) { player.volume = volume }
    LaunchedEffect(seek) { seek?.let { player.seekToTime(CMTimeMakeWithSeconds(it.positionMs / MS_PER_SECOND, PREFERRED_TIMESCALE)) } }
    LaunchedEffect(player) {
        while (true) {
            val duration = player.currentItem?.duration?.let { CMTimeGetSeconds(it) }?.takeIf { it.isFinite() } ?: 0.0 // NaN until loaded
            val position = CMTimeGetSeconds(player.currentTime()).takeIf { it.isFinite() } ?: 0.0
            if (position > 0.0) firstFrame.value()
            progress.value((position * MS_PER_SECOND).toLong(), (duration * MS_PER_SECOND).toLong())
            delay(PROGRESS_POLL_MS)
        }
    }
    LaunchedEffect(paused) { if (paused) player.pause() else player.play() }
    UIKitView(
        factory = { UIView().apply { this.layer.addSublayer(layer) } },
        modifier = modifier,
        onResize = { _, rect ->
            CATransaction.begin()
            CATransaction.setValue(true, forKey = kCATransactionDisableActions)
            layer.frame = rect
            CATransaction.commit()
        },
    )
}
