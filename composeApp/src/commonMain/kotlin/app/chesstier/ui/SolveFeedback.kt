package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay

/** Where a puzzle is after the player's move: still playing, celebrating the solve, or ready for the next position (#478). */
enum class SolvePhase { PLAYING, CELEBRATING, READY }

object SolveTiming {
    /** Pause between the solving move and "Próxima posição"; the board stays visible and untouched meanwhile. */
    const val PAUSE_MS = 1200L
    /** With "reduce motion" the confirmation is static and the button needs no waiting. */
    const val PAUSE_REDUCED_MS = 0L

    fun pauseMs(reduceMotion: Boolean): Long = if (reduceMotion) PAUSE_REDUCED_MS else PAUSE_MS
}

/** Pure state: [elapsedMs] since the solving move. */
fun solvePhase(solved: Boolean, elapsedMs: Long, reduceMotion: Boolean): SolvePhase = when {
    !solved -> SolvePhase.PLAYING
    elapsedMs < SolveTiming.pauseMs(reduceMotion) -> SolvePhase.CELEBRATING
    else -> SolvePhase.READY
}

/** True when the system asks for less motion; provided once at the app root. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** The system "reduce motion" preference (Android animator scale 0, iOS Reduce Motion; false on desktop). */
@Composable
expect fun rememberSystemReduceMotion(): Boolean

/**
 * Reads the system "reduce motion" preference at the moment it is called (#773, AC-REV-09), so a change made while the
 * app is open (Android "remove animations") counts from the next use, not only after a restart. Provided at the app root.
 */
val LocalReduceMotionNow = staticCompositionLocalOf<() -> Boolean> { { false } }

@Composable
expect fun rememberSystemReduceMotionNow(): () -> Boolean

/** Phase of the current puzzle: restarts the pause whenever [solved] flips or [key] (the position) changes. */
@Composable
fun rememberSolvePhase(solved: Boolean, key: Any?): SolvePhase {
    val reduce = LocalReduceMotion.current
    var elapsed by remember(key, solved) { mutableStateOf(0L) }
    LaunchedEffect(key, solved, reduce) {
        if (solved) {
            val pause = SolveTiming.pauseMs(reduce)
            if (pause > 0) delay(pause)
            elapsed = pause
        }
    }
    return solvePhase(solved, elapsed, reduce)
}
