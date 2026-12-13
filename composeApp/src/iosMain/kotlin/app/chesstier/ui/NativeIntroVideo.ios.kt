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
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.pause
import platform.AVFoundation.status
import platform.AVFoundation.error
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError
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

private const val PROGRESS_POLL_MS = 250L
private const val MS_PER_SECOND = 1000.0
private const val PREFERRED_TIMESCALE = 600

private const val TAG = "ChessTier/iOS"

private fun IntroVideoSource.toUrl(): NSURL? {
    val path = when (this) {
        IntroVideoSource.Pending -> null
        is IntroVideoSource.LocalFile -> path
    }
    if (path == null) return null
    val exists = NSFileManager.defaultManager.fileExistsAtPath(path)
    if (!exists) logError("vídeo: arquivo não existe em $path")
    return path.takeIf { exists }?.let { NSURL.fileURLWithPath(it) }
}

private fun logError(message: String) = println("[$TAG] ERRO $message")

/** Sessão de áudio playback: sem ela o filme toca mudo com o botão de silêncio ligado e o erro da sessão passa batido. */
@OptIn(ExperimentalForeignApi::class)
private fun activatePlaybackSession() = memScoped {
    val err = alloc<ObjCObjectVar<NSError?>>()
    val session = AVAudioSession.sharedInstance()
    if (!session.setCategory(AVAudioSessionCategoryPlayback, error = err.ptr)) logError("vídeo: setCategory falhou: ${err.value?.localizedDescription}")
    if (!session.setActive(true, error = err.ptr)) logError("vídeo: setActive falhou: ${err.value?.localizedDescription}")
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
    val item = remember(url) { AVPlayerItem(uRL = url) }
    val player = remember(item) {
        println("[$TAG] vídeo: abrindo ${url.path}")
        activatePlaybackSession()
        AVPlayer(playerItem = item)
    }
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
        var failureReported = false
        while (true) {
            // Arquivo que o AVPlayer não decodifica (webm/VP9, mp4 corrompido): sem isto ficava carregando para sempre.
            if (!failureReported && item.status == AVPlayerItemStatusFailed) {
                failureReported = true
                logError("vídeo: AVPlayerItem falhou: ${item.error?.localizedDescription} (${item.error?.code})")
                unavailable.value()
            }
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
