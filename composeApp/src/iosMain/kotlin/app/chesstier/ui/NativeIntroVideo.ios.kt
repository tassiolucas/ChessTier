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
import platform.AVFoundation.automaticallyWaitsToMinimizeStalling
import kotlin.time.TimeSource
import platform.AVFoundation.pause
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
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
import kotlinx.cinterop.ObjCClass
import kotlinx.cinterop.readValue
import kotlinx.cinterop.ExportObjCClass
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.UIKit.UIViewMeta

private const val PROGRESS_POLL_MS = 250L
private const val MS_PER_SECOND = 1000.0
private const val PREFERRED_TIMESCALE = 600

private const val TAG = "ChessTier/iOS"

private fun IntroVideoSource.toUrl(): NSURL? {
    // The R2 film is faststart and answers Range: AVPlayer shows the first frame after the first bytes (AC-VID-09).
    if (this is IntroVideoSource.Remote) return NSURL.URLWithString(url)
    val path = when (this) {
        IntroVideoSource.Pending, is IntroVideoSource.Remote -> null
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
    onBuffering: (Boolean) -> Unit,
    onFinished: () -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier,
) {
    val url = remember(source) { source.toUrl() }
    val finished = rememberUpdatedState(onFinished)
    val unavailable = rememberUpdatedState(onUnavailable)
    val firstFrame = rememberUpdatedState(onFirstFrame)
    val progress = rememberUpdatedState(onProgress)
    val buffering = rememberUpdatedState(onBuffering)
    if (url == null) {
        LaunchedEffect(Unit) { unavailable.value() }
        return
    }
    val item = remember(url) { AVPlayerItem(uRL = url) }
    val player = remember(item) {
        println("[$TAG] vídeo: abrindo ${url.absoluteString}")
        activatePlaybackSession()
        AVPlayer(playerItem = item).apply {
            // Short clip (6,9 MB): start on the first frames instead of waiting for a "likely to keep up" buffer.
            if (source is IntroVideoSource.Remote) automaticallyWaitsToMinimizeStalling = false
        }
    }
    val opened = remember(player) { TimeSource.Monotonic.markNow() }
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
        var firstFrameLogged = false
        while (true) {
            // Arquivo que o AVPlayer não decodifica (webm/VP9, mp4 corrompido): sem isto ficava carregando para sempre.
            if (!failureReported && item.status == AVPlayerItemStatusFailed) {
                failureReported = true
                logError("vídeo: AVPlayerItem falhou: ${item.error?.localizedDescription} (${item.error?.code})")
                unavailable.value()
            }
            val duration = player.currentItem?.duration?.let { CMTimeGetSeconds(it) }?.takeIf { it.isFinite() } ?: 0.0 // NaN until loaded
            val position = CMTimeGetSeconds(player.currentTime()).takeIf { it.isFinite() } ?: 0.0
            if (position > 0.0) {
                if (!firstFrameLogged) { firstFrameLogged = true; println("[ChessTier/Video] 1o quadro em ${opened.elapsedNow().inWholeMilliseconds} ms (${if (source is IntroVideoSource.Remote) "streaming" else "arquivo"})") }
                firstFrame.value()
            }
            // Playing wanted but the player is waiting for data: the spinner (#959).
            buffering.value(player.timeControlStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate)
            progress.value((position * MS_PER_SECOND).toLong(), (duration * MS_PER_SECOND).toLong())
            delay(PROGRESS_POLL_MS)
        }
    }
    LaunchedEffect(paused) { if (paused) player.pause() else player.play() }
    UIKitView(
        // O AVPlayerLayer é a própria layer da view (layerClass): ele acompanha o tamanho da view sozinho, sem depender de
        // onResize (cujo rect vem na posição da tela, não em 0,0, e deixava o filme fora da área visível: tela branca, só o som).
        factory = { PlayerView(player) },
        modifier = modifier,
        update = { it.attach(player) },
    )
}

/** UIView cuja layer é um AVPlayerLayer, com fundo preto (nunca o branco do sistema atrás do filme). */
@OptIn(ExperimentalForeignApi::class)
@ExportObjCClass
private class PlayerView(player: AVPlayer) : UIView(frame = CGRectZero.readValue()) {
    init {
        backgroundColor = UIColor.blackColor
        opaque = true
        clipsToBounds = true
        attach(player)
    }

    fun attach(player: AVPlayer) {
        val playerLayer = layer as AVPlayerLayer
        playerLayer.player = player
        playerLayer.videoGravity = AVLayerVideoGravityResizeAspect
        playerLayer.backgroundColor = UIColor.blackColor.CGColor
    }

    companion object : UIViewMeta() {
        override fun layerClass(): ObjCClass = AVPlayerLayer
    }
}
