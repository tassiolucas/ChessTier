package app.chesstier.ui

import androidx.compose.runtime.Composable

private object SilentPlayer : SoundPlayer {
    override fun play(bytes: ByteArray) = Unit // the desktop is a prototype and javax.sound reads no ogg
    override fun stop() = Unit
}

@Composable
actual fun rememberSoundPlayer(): SoundPlayer = SilentPlayer

@Composable
actual fun rememberAppInForeground(): Boolean = true
