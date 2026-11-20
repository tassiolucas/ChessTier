package app.chesstier.ui.lessons

import app.chesstier.ui.SolvePhase
import app.chesstier.ui.rememberSolvePhase
import app.chesstier.resources.solve_bubble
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
import app.chesstier.MoveHighlight
import app.chesstier.TrainingFacade
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.resources.*
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.DsButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Free training: replays at random the lesson positions already solved; never touches the lesson progress. */
@Composable
fun LessonReviewScreen(facade: TrainingFacade, onBack: () -> Unit) {
    val run by facade.puzzleRun.collectAsState()
    val scope = rememberCoroutineScope()
    var unavailable by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var solvedTo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (facade.puzzleRun.value == null) unavailable = !facade.startLessonReview() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DsButton(stringResource(Res.string.lesson_back), onBack)
        Text(stringResource(Res.string.review_title), style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        if (unavailable) {
            Text(stringResource(Res.string.review_unavailable), color = ChessTier.colors.support)
            return@Column
        }
        val current = run ?: return@Column
        val opening = rememberPuzzleOpening(current)
        val shownFen = opening.fenToShow(current.fen)
        val shownGame = remember(shownFen) { ChessGame.fromFen(shownFen) }
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        val startFen = remember(current.puzzleId) { current.fen }
        val white = game.fen().split(' ').getOrNull(1) != "b"
        val interaction = remember(current.fen, current.solved, opening.ready) {
            BoardInteraction(
                canPick = { sq -> opening.ready && !current.solved && game.pieceAt(sq)?.let { it.isUpperCase() == white } == true },
                targetsFrom = { sq -> game.legalMoves().filter { it.from == sq }.map { it.to }.toSet() },
                onMove = { from, to ->
                    val promo = game.promotionChoices(from, to).firstOrNull { it.lowercaseChar() == 'q' }
                    scope.launch {
                        val attempt = facade.puzzleMove(from + to + (promo?.lowercaseChar() ?: ""))
                        wrong = attempt == PuzzleAttempt.Wrong
                        if ((attempt as? PuzzleAttempt.Correct)?.solved == true) solvedTo = to
                    }
                },
            )
        }
        val hint = current.hint
        val phase = rememberSolvePhase(current.solved, current.fen)
        ChessBoardView(
            placement = shownGame.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = opening.highlight(current.fen, startFen)?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
            hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
            flashSquares = (hint as? PuzzleHint.FromSquare)?.let { setOf(it.square) } ?: emptySet(),
            interaction = interaction,
            modifier = Modifier.fillMaxWidth(),
            solvedSquare = solvedTo.takeIf { current.solved },
        )
        val message = when {
            !opening.ready -> stringResource(Res.string.lesson_puzzle_opponent_move)
            current.solved && phase == SolvePhase.CELEBRATING -> stringResource(Res.string.solve_bubble)
            current.solved -> stringResource(Res.string.lesson_puzzle_right)
            wrong -> stringResource(Res.string.lesson_puzzle_wrong)
            hint != null -> lessonPuzzleHintText(hint).orEmpty()
            else -> stringResource(Res.string.lesson_puzzle_prompt)
        }
        Text(message, color = ChessTier.colors.ink)
        if (phase == SolvePhase.READY) {
            DsButton(
                stringResource(Res.string.lesson_puzzle_next),
                { scope.launch { facade.endPuzzle(); wrong = false; solvedTo = null; unavailable = !facade.startLessonReview() } },
                Modifier.fillMaxWidth(), primary = true,
            )
        } else {
            DsButton(stringResource(Res.string.lesson_puzzle_hint), { if (opening.ready) facade.puzzleHint() }, Modifier.fillMaxWidth())
        }
    }
}
