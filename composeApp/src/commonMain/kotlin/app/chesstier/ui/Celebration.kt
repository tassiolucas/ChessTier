package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import app.chesstier.celebration.CelebrationFrame
import app.chesstier.celebration.CelebrationKind
import app.chesstier.celebration.celebrationFrame
import app.chesstier.celebration.shouldPlayCelebrationSound
import app.chesstier.resources.Res

private const val SOUND_PATH = "files/sound/celebration.ogg"

/**
 * Drives the entrance of an end screen (#487): the frame to draw now, and the jingle played once together with the title pop.
 * Honours "reduce motion" (final frame at once), the app mute and the background.
 */
@Composable
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
fun rememberCelebration(kind: CelebrationKind, cardCount: Int): CelebrationFrame {
    val reduce = LocalReduceMotion.current
    val muted by rememberUpdatedState(LocalAppMuted.current)
    val foreground = rememberAppInForeground()
    val foregroundNow by rememberUpdatedState(foreground)
    val player = rememberSoundPlayer()
    var elapsed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(reduce) {
        if (reduce) return@LaunchedEffect
        val start = androidx.compose.runtime.withFrameMillis { it }
        while (elapsed < kind.totalMs) elapsed = androidx.compose.runtime.withFrameMillis { it } - start
    }
    LaunchedEffect(Unit) {
        if (shouldPlayCelebrationSound(muted, foregroundNow)) runCatching { player.play(Res.readBytes(SOUND_PATH)) }
    }
    LaunchedEffect(foreground) { if (!foreground) player.stop() }
    return celebrationFrame(kind, elapsed, reduce, cardCount)
}
