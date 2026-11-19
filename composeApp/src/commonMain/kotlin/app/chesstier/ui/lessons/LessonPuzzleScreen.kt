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
    var wrong by remember(stop) { mutableStateOf(false) }
    var solvedTo by remember(stop) { mutableStateOf<String?>(null) }
    // Until this stop's own position is mounted, a run left by the previous lesson must not be drawn.
    var mounted by remember(stop) { mutableStateOf(false) }
    val finished = progress.completed >= stop.number
    LaunchedEffect(stop, progress.completed, progress.positionsSolved) {
        if (!finished) unavailable = !facade.ensureTrailPuzzle(stop, trail)
        mounted = true
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    val total = (stop.kind as? LessonFormat.Puzzles)?.positions ?: 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DsButton(stringResource(Res.string.lesson_back), onBack)
        }
        Text(stop.name, style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        if (finished) {
            DsButton(stringResource(Res.string.lesson_puzzle_finish), onBack, Modifier.fillMaxWidth(), primary = true)
            return@Column
        }
        if (unavailable) {
            Text(stringResource(Res.string.lesson_puzzle_unavailable), color = ChessTier.colors.support)
            return@Column
        }
        Text(stringResource(Res.string.lesson_puzzle_counter, progress.positionsSolved + if (run?.solved == true && mounted) 0 else 1, total), color = ChessTier.colors.support)
        val current = run?.takeIf { mounted } ?: return@Column
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        // The side comes from the run, fixed for the position: the live FEN flips once the solving move is played (#493).
        val white = current.userWhite
        val interaction = remember(current.fen, current.solved) {
            BoardInteraction(
                canPick = { sq -> !current.solved && game.pieceAt(sq)?.let { it.isUpperCase() == white } == true },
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
            placement = game.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = null,
            hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
            interaction = interaction,
            modifier = Modifier.fillMaxWidth(),
            solvedSquare = solvedTo.takeIf { current.solved },
        )
        val message = when {
            current.solved && phase == SolvePhase.CELEBRATING -> stringResource(Res.string.solve_bubble)
            current.solved -> stringResource(Res.string.lesson_puzzle_right)
            tableNotice == PuzzleTableNotice.SET_UP -> stringResource(Res.string.lesson_puzzle_table_setup)
            tableNotice == PuzzleTableNotice.UNDO -> stringResource(Res.string.lesson_puzzle_table_undo)
            tableNotice == PuzzleTableNotice.PLAY_REPLY -> stringResource(Res.string.lesson_puzzle_table_reply)
            wrong -> stringResource(Res.string.lesson_puzzle_wrong)
            hint is PuzzleHint.FromSquare -> stringResource(Res.string.lesson_puzzle_hint_piece, hint.square)
            hint is PuzzleHint.Theme -> stringResource(Res.string.lesson_puzzle_hint_theme, hint.concepts.joinToString { it.name.lowercase().replace('_', ' ') })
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
                        unavailable = !facade.startTrailPuzzle(stop, trail)
                    }
                },
                Modifier.fillMaxWidth(),
                primary = true,
            )
        } else if (!current.solved) {
            DsButton(stringResource(Res.string.lesson_puzzle_hint), { scope.launch { facade.puzzleHintOnTable() } }, Modifier.fillMaxWidth())
        }
    }
}
