package app.chesstier.ui.trail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.chesstier.trail.StopLevel
import app.chesstier.trail.Trail
import app.chesstier.trail.TrailProgress
import app.chesstier.trail.TrailStop

enum class TrailRowState { Done, Current, Locked }

enum class TrailRowKind { Puzzle, Game }

/** One stop of the trail ("Linha da trilha" of the design). Only the [TrailRowState.Current] row reacts to taps. */
@Composable
fun TrailRow(
    number: Int,
    title: String,
    subtitle: String,
    level: StopLevel,
    state: TrailRowState,
    kind: TrailRowKind,
    playLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
}

/** Neighbourhood trail screen (board 2i). */
@Composable
fun TrailContent(trail: Trail, progress: TrailProgress, onOpenStop: (TrailStop) -> Unit, onBack: () -> Unit) {
}
