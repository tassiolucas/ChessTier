package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Plays the celebration jingle on the media stream (so the system media volume applies). */
interface SoundPlayer {
    fun play(bytes: ByteArray)
    fun stop()
}

/** A player tied to the screen: it stops when the composable leaves. No-op where the platform cannot play ogg. */
@Composable
expect fun rememberSoundPlayer(): SoundPlayer

/** False while the app is in the background (Android: below STARTED). */
@Composable
expect fun rememberAppInForeground(): Boolean

/** The app voice mute (profile setting); the celebration sound obeys it. Provided by `App`. */
val LocalAppMuted = staticCompositionLocalOf { false }
