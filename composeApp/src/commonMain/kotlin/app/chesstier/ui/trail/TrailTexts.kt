package app.chesstier.ui.trail

import app.chesstier.resources.*
import app.chesstier.trail.StopKind
import app.chesstier.trail.TrailStop
import org.jetbrains.compose.resources.StringResource
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource

private val sarahStops: List<StringResource> = listOf(
    Res.string.trail_sarah_stop_1, Res.string.trail_sarah_stop_2, Res.string.trail_sarah_stop_3,
    Res.string.trail_sarah_stop_4, Res.string.trail_sarah_stop_5, Res.string.trail_sarah_stop_6,
    Res.string.trail_sarah_stop_7, Res.string.trail_sarah_stop_8, Res.string.trail_sarah_stop_9,
    Res.string.trail_sarah_stop_10, Res.string.trail_sarah_stop_11, Res.string.trail_sarah_stop_12,
    Res.string.trail_sarah_stop_13, Res.string.trail_sarah_stop_14, Res.string.trail_sarah_stop_15,
)

/** Hint line of a stop of the Rua dos Gatos (provisional design copy, one string per stop). */
fun sarahStopHint(stop: TrailStop): StringResource = sarahStops[stop.number - 1]

/** Puzzle stops read "enigma · N posições · hint"; game stops carry the whole line in the hint. */
@Composable
fun stopSubtitle(stop: TrailStop): String {
    val hint = stringResource(sarahStopHint(stop))
    return when (val kind = stop.kind) {
        is StopKind.Puzzles -> stringResource(Res.string.trail_puzzle_subtitle, kind.positions, hint)
        is StopKind.ShortGame, StopKind.FullGame -> hint
    }
}
