package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import app.chesstier.match.HistoryWalker
import app.chesstier.match.JumpPacing

/**
 * The ply the board shows while a jump through the history animates (#773, AC-REV-06..09).
 * [shown] walks toward [target] one ply at a time, fast at first and slowing down; it equals [target] at rest.
 */
class HistoryWalk(val shown: Int, val target: Int, private val stepMs: Long, private val normalMs: Int) {
    val atRest: Boolean get() = shown == target

    /** How long the board animates the ply it shows now: the pace of the walk while walking, the game's normal slide at rest. */
    val slideMs: Int get() = if (atRest) normalMs else stepMs.toInt().coerceAtLeast(1)
}

/**
 * Follows [target] (the ply the person asked for) with a [HistoryWalker]. A new [target] only moves the destination
 * of the walk in progress; a new [resetKey] (new game, move played, other review) shows [target] at once.
 * With the system's "reduce motion" the board jumps straight there.
 */
@Composable
fun rememberHistoryWalk(target: Int, resetKey: Any?): HistoryWalk {
    val normalMs = LocalSlideMs.current
    val reduceMotion by rememberUpdatedState(LocalReduceMotion.current)
    // The system setting is read at the start of each jump, not once at app start (AC-REV-09).
    val systemReduceMotionNow by rememberUpdatedState(LocalReduceMotionNow.current)
    val scope = rememberCoroutineScope()
    var shown by remember(resetKey, normalMs) { mutableIntStateOf(target) }
    var stepMs by remember(resetKey, normalMs) { mutableLongStateOf(normalMs.toLong()) }
    val walker = remember(resetKey, normalMs) {
        HistoryWalker(scope, JumpPacing(normalMs.toLong().coerceAtLeast(1L)), target, { reduceMotion || systemReduceMotionNow() }) { ply, ms ->
            shown = ply
            stepMs = ms
        }
    }
    LaunchedEffect(walker, target) { walker.goTo(target) }
    return HistoryWalk(shown, target, stepMs, normalMs)
}
