package app.chesstier.ui.lessons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.chesstier.TrainingFacade
import app.chesstier.puzzle.PuzzleOpening
import app.chesstier.ui.LocalSlideMs
import kotlinx.coroutines.delay

private const val BEFORE_MOVE_MS = 450L
private const val AFTER_MOVE_MS = 350L

/** Plays the opening of a position: the opponent's move slides in and stays marked, then the player's turn begins (#480). */
@Composable
fun rememberPuzzleOpening(run: TrainingFacade.PuzzleRun): PuzzleOpening {
    var opening by remember(run.puzzleId, run.lead) { mutableStateOf(PuzzleOpening(run.lead)) }
    val slideMs = LocalSlideMs.current
    LaunchedEffect(run.puzzleId, run.lead) {
        if (opening.ready) return@LaunchedEffect
        delay(BEFORE_MOVE_MS)
        opening = opening.advance()
        delay(slideMs + AFTER_MOVE_MS)
        opening = opening.advance()
    }
    return opening
}
