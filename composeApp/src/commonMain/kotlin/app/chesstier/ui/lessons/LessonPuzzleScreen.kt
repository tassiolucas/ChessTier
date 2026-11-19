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
import app.chesstier.MoveHighlight
import app.chesstier.TrainingFacade
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleTableNotice
import app.chesstier.resources.*
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.Lesson
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PaperButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Plays the positions of one puzzle stop; the facade owns the progress, this screen only shows it. */
@Composable
fun LessonPuzzleScreen(facade: TrainingFacade, trail: TutorLessons, stop: Lesson, onBack: () -> Unit) {
    val all by facade.tutorLessons.collectAsState()
    val progress = all.of(trail.tutorId)
    val run by facade.puzzleRun.collectAsState()
    val scope = rememberCoroutineScope()
    var unavailable by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    val finished = progress.completed >= stop.number
    LaunchedEffect(stop, progress.completed, progress.positionsSolved) {
        if (!finished && facade.puzzleRun.value == null) unavailable = !facade.startTrailPuzzle(stop, trail)
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    val total = (stop.kind as? LessonFormat.Puzzles)?.positions ?: 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PaperButton(stringResource(Res.string.lesson_back), onBack)
        }
        Text(stop.name, style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        if (finished) {
            PaperButton(stringResource(Res.string.lesson_puzzle_finish), onBack, Modifier.fillMaxWidth(), primary = true)
            return@Column
        }
        if (unavailable) {
            Text(stringResource(Res.string.lesson_puzzle_unavailable), color = ChessTier.colors.support)
            return@Column
        }
        Text(stringResource(Res.string.lesson_puzzle_counter, progress.positionsSolved + if (run?.solved == true) 0 else 1, total), color = ChessTier.colors.support)
        val current = run ?: return@Column
        val opening = rememberPuzzleOpening(current)
        val shownFen = opening.fenToShow(current.fen)
        val shown = remember(shownFen) { ChessGame.fromFen(shownFen) }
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
                    }
                },
            )
        }
        val hint = current.hint
        val tableNotice by facade.puzzleTableNotice.collectAsState()
        ChessBoardView(
            placement = shown.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = opening.highlight(current.fen, startFen)?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
            hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
            flashSquares = (hint as? PuzzleHint.FromSquare)?.let { setOf(it.square) } ?: emptySet(),
            interaction = interaction,
            modifier = Modifier.fillMaxWidth(),
        )
        val message = when {
            !opening.ready -> stringResource(Res.string.lesson_puzzle_opponent_move)
            current.solved -> stringResource(Res.string.lesson_puzzle_right)
            tableNotice == PuzzleTableNotice.SET_UP -> stringResource(Res.string.lesson_puzzle_table_setup)
            tableNotice == PuzzleTableNotice.UNDO -> stringResource(Res.string.lesson_puzzle_table_undo)
            tableNotice == PuzzleTableNotice.PLAY_REPLY -> stringResource(Res.string.lesson_puzzle_table_reply)
            wrong -> stringResource(Res.string.lesson_puzzle_wrong)
            hint != null -> lessonPuzzleHintText(hint).orEmpty()
            else -> stringResource(Res.string.lesson_puzzle_prompt)
        }
        Text(message, color = ChessTier.colors.ink)
        if (current.solved) {
            PaperButton(
                stringResource(Res.string.lesson_puzzle_next),
                {
                    scope.launch {
                        facade.endPuzzle()
                        wrong = false
                        unavailable = !facade.startTrailPuzzle(stop, trail)
                    }
                },
                Modifier.fillMaxWidth(),
                primary = true,
            )
        } else {
            PaperButton(stringResource(Res.string.lesson_puzzle_hint), { if (opening.ready) scope.launch { facade.puzzleHintOnTable() } }, Modifier.fillMaxWidth())
        }
    }
}
