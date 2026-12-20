package app.chesstier.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.chesstier.platform.logError
import java.io.File

/** MediaPlayer on the media stream; a bad file is logged, never thrown. */
private class AndroidSoundPlayer(private val context: Context) : SoundPlayer {
    private var current: MediaPlayer? = null

    override fun play(bytes: ByteArray) {
        stop()
        try {
            val file = File(context.cacheDir, "sfx-${bytes.contentHashCode()}.snd").also { if (!it.exists() || it.length() != bytes.size.toLong()) it.writeBytes(bytes) }
            val player = MediaPlayer()
            player.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            player.setDataSource(file.path)
            player.setOnCompletionListener { release(it) }
            player.setOnErrorListener { p, what, extra -> logError("Celebration sound failed (what=$what, extra=$extra)"); release(p); true }
            player.setOnPreparedListener { it.start() }
            current = player
            player.prepareAsync()
        } catch (e: Exception) {
            logError("Celebration sound failed", e)
            stop()
        }
    }

    override fun stop() { current?.let { release(it) }; current = null }

    private fun release(player: MediaPlayer) { runCatching { player.release() }; if (current === player) current = null }
}

@Composable
actual fun rememberSoundPlayer(): SoundPlayer {
    val context = LocalContext.current.applicationContext
    val player = remember { AndroidSoundPlayer(context) }
    DisposableEffect(player) { onDispose { player.stop() } }
    return player
}

@Composable
actual fun rememberAppInForeground(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var started by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return started
}
