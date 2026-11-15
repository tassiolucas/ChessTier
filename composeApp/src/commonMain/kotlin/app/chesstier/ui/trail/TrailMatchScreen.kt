package app.chesstier.ui.trail

import androidx.compose.runtime.Composable

/** What the resident match screen (2j) shows; the decisions come from the facade. */
data class TrailMatchUi(
    val name: String,
    val elo: Int,
    val kicker: String,
    val speech: String,
    val turn: String,
    val placement: String,
    val theirClock: String,
    val yourClock: String,
)

/** Resident match (2j); with [optionsOpen] the Options sheet of 2j-b covers the bottom. */
@Composable
fun TrailMatchScreen(
    ui: TrailMatchUi,
    optionsOpen: Boolean,
    onOptions: () -> Unit,
    onCloseOptions: () -> Unit,
    onBoard: () -> Unit,
    onAppearance: () -> Unit,
    onHint: () -> Unit,
    onResign: () -> Unit,
) {
}
