package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import app.chesstier.lessons.IntroVideoSource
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
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier,
) {
    val url = remember(source) { source.toUrl() }
    val finished = rememberUpdatedState(onFinished)
    val unavailable = rememberUpdatedState(onUnavailable)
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
