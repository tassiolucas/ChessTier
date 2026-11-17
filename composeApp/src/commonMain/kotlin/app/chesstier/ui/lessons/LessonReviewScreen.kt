package app.chesstier.ui.lessons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.resources.*
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PaperButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Free training: replays at random the lesson positions already solved; never touches the lesson progress. */
@Composable
fun LessonReviewScreen(facade: TrainingFacade, onBack: () -> Unit) {
    val run by facade.puzzleRun.collectAsState()
    val scope = rememberCoroutineScope()
    var unavailable by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (facade.puzzleRun.value == null) unavailable = !facade.startLessonReview() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PaperButton(stringResource(Res.string.lesson_back), onBack)
        Text(stringResource(Res.string.review_title), style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        if (unavailable) {
            Text(stringResource(Res.string.review_unavailable), color = ChessTier.colors.support)
            return@Column
        }
        val current = run ?: return@Column
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        val white = game.fen().split(' ').getOrNull(1) != "b"
        val interaction = remember(current.fen, current.solved) {
            BoardInteraction(
                canPick = { sq -> !current.solved && game.pieceAt(sq)?.let { it.isUpperCase() == white } == true },
                targetsFrom = { sq -> game.legalMoves().filter { it.from == sq }.map { it.to }.toSet() },
                onMove = { from, to ->
                    val promo = game.promotionChoices(from, to).firstOrNull { it.lowercaseChar() == 'q' }
                    scope.launch { wrong = facade.puzzleMove(from + to + (promo?.lowercaseChar() ?: "")) == PuzzleAttempt.Wrong }
                },
            )
        }
        val hint = current.hint
        ChessBoardView(
            placement = game.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = null,
            hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
            interaction = interaction,
            modifier = Modifier.fillMaxWidth(),
        )
        val message = when {
            current.solved -> stringResource(Res.string.lesson_puzzle_right)
            wrong -> stringResource(Res.string.lesson_puzzle_wrong)
            hint is PuzzleHint.FromSquare -> stringResource(Res.string.lesson_puzzle_hint_piece, hint.square)
            hint is PuzzleHint.Theme -> stringResource(Res.string.lesson_puzzle_hint_theme, hint.concepts.joinToString { it.name.lowercase().replace('_', ' ') })
            else -> stringResource(Res.string.lesson_puzzle_prompt)
        }
        Text(message, color = ChessTier.colors.ink)
        if (current.solved) {
            PaperButton(
                stringResource(Res.string.lesson_puzzle_next),
                { scope.launch { facade.endPuzzle(); wrong = false; unavailable = !facade.startLessonReview() } },
                Modifier.fillMaxWidth(), primary = true,
            )
        } else {
            PaperButton(stringResource(Res.string.lesson_puzzle_hint), { facade.puzzleHint() }, Modifier.fillMaxWidth())
        }
    }
}
