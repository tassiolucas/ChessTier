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
import app.chesstier.puzzle.PuzzleTableNotice
import app.chesstier.resources.*
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.Lesson
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.DsButton
import androidx.compose.runtime.saveable.rememberSaveable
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
    // Everything the screen remembers is keyed by the stop: nothing of one lesson survives into another (#493).
    var wrong by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf(false) }
    var solvedTo by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf<String?>(null) }
    // Until this stop's own position is mounted, a run left by the previous lesson must not be drawn.
    var mounted by remember(stop) { mutableStateOf(false) }
    val finished = progress.completed >= stop.number
    // Opened already done = review (#512); finished while here = the completion screen (#531).
    val openedDone = remember { progress.completed >= stop.number }
    val completion by facade.lessonCompletion.collectAsState()
    /** Index of the position being redone (#512); null = not redoing. Redo is free practice: nothing is counted. */
    var redoIndex by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf<Int?>(null) }
    LaunchedEffect(stop, progress.completed, progress.positionsSolved) {
        if (!finished) unavailable = !facade.ensureTrailPuzzle(stop, trail)
        mounted = true
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    if (finished && !openedDone && redoIndex == null) {
        LessonCompleteScreen(
            lessonName = stop.name,
            elo = completion?.takeIf { it.number == stop.number && it.tutorId == trail.tutorId }?.elo,
            footer = (stop.number + 1).takeIf { it <= trail.lessons.size }
                ?.let { stringResource(Res.string.lesson_complete_next_unlocked, it) } ?: stringResource(Res.string.lesson_complete_all_done),
            onContinue = { facade.dismissLessonCompletion(); onBack() },
        )
        return
    }
    val total = (stop.kind as? LessonFormat.Puzzles)?.positions ?: 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DsButton(stringResource(Res.string.lesson_back), onBack)
        }
        Text(stop.name, style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        if (finished && redoIndex == null) {
            LessonDoneReview(
                onRedo = { scope.launch { unavailable = !facade.startLessonRedo(stop, trail, restart = true); wrong = false; solvedTo = null; redoIndex = 0 } },
                onBack = onBack,
            )
            return@Column
        }
        if (redoIndex != null) Text(stringResource(Res.string.lesson_redo_notice), color = ChessTier.colors.support)
        if (unavailable) {
            Text(stringResource(Res.string.lesson_puzzle_unavailable), color = ChessTier.colors.support)
            return@Column
        }
        val shown = redoIndex?.plus(1) ?: (progress.positionsSolved + if (run?.solved == true && mounted) 0 else 1)
        Text(stringResource(Res.string.lesson_puzzle_counter, shown, total), color = ChessTier.colors.support)
        val current = run?.takeIf { mounted } ?: return@Column
        val opening = rememberPuzzleOpening(current)
        val shownFen = opening.fenToShow(current.fen)
        val shownGame = remember(shownFen) { ChessGame.fromFen(shownFen) }
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        val startFen = remember(current.puzzleId) { current.fen }
        // The side comes from the run, fixed for the position: the live FEN flips once the solving move is played (#493).
        val white = current.userWhite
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
        val tableNotice by facade.puzzleTableNotice.collectAsState()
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
            tableNotice == PuzzleTableNotice.SET_UP -> stringResource(Res.string.lesson_puzzle_table_setup)
            tableNotice == PuzzleTableNotice.UNDO -> stringResource(Res.string.lesson_puzzle_table_undo)
            tableNotice == PuzzleTableNotice.PLAY_REPLY -> stringResource(Res.string.lesson_puzzle_table_reply)
            wrong -> stringResource(Res.string.lesson_puzzle_wrong)
            hint != null -> lessonPuzzleHintText(hint).orEmpty()
            else -> stringResource(Res.string.lesson_puzzle_prompt)
        }
        Text(message, color = ChessTier.colors.ink)
        if (phase == SolvePhase.READY) {
            DsButton(
                stringResource(Res.string.lesson_puzzle_next),
                {
                    scope.launch {
                        facade.endPuzzle()
                        wrong = false
                        solvedTo = null
                        val redo = redoIndex
                        when {
                            redo == null -> unavailable = !facade.startTrailPuzzle(stop, trail)
                            redo + 1 >= total -> redoIndex = null // last position: back to the review state
                            else -> { unavailable = !facade.startLessonRedo(stop, trail, restart = false); redoIndex = redo + 1 }
                        }
                    }
                },
                Modifier.fillMaxWidth(),
                primary = true,
            )
        } else if (!current.solved) {
            DsButton(stringResource(Res.string.lesson_puzzle_hint), { if (opening.ready) scope.launch { facade.puzzleHintOnTable() } }, Modifier.fillMaxWidth())
        }
    }
}

/** A done lesson opens here, never empty: it can be redone as free practice or left (#512). */
@Composable
internal fun LessonDoneReview(onRedo: () -> Unit, onBack: () -> Unit) {
    Text(stringResource(Res.string.lesson_done_review_title), style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.ink))
    Text(stringResource(Res.string.lesson_redo_notice), color = ChessTier.colors.support)
    DsButton(stringResource(Res.string.lesson_redo), onRedo, Modifier.fillMaxWidth(), primary = true)
    DsButton(stringResource(Res.string.lesson_back_to_lessons), onBack, Modifier.fillMaxWidth())
}
