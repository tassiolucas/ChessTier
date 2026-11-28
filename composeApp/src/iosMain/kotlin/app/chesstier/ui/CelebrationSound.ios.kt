package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSData
import platform.Foundation.NSNotificationCenter
import platform.Foundation.create
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationState

@OptIn(ExperimentalForeignApi::class)
private class IosSoundPlayer : SoundPlayer {
    private var player: AVAudioPlayer? = null

    override fun play(bytes: ByteArray) {
        stop()
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        player = AVAudioPlayer(data = data, error = null)?.also { it.prepareToPlay(); it.play() }
    }

    override fun stop() { player?.stop(); player = null }
}

@Composable
actual fun rememberSoundPlayer(): SoundPlayer {
    val player = remember { IosSoundPlayer() }
    DisposableEffect(player) { onDispose { player.stop() } }
    return player
}

@Composable
actual fun rememberAppInForeground(): Boolean {
    var active by remember { mutableStateOf(UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateActive) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val refresh = { _: platform.Foundation.NSNotification? -> active = UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateActive }
        val tokens = listOf("UIApplicationDidBecomeActiveNotification", "UIApplicationWillResignActiveNotification")
            .map { center.addObserverForName(it, null, null, refresh) }
        onDispose { tokens.forEach(center::removeObserver) }
    }
    return active
}
