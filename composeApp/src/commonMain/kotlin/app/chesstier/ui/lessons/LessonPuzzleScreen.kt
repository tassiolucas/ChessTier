package app.chesstier.ui.lessons

import app.chesstier.coach.reaction.Expression
import app.chesstier.ui.SolvePhase
import app.chesstier.ui.rememberSolvePhase
import app.chesstier.resources.solve_bubble
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.platform.testTag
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
import app.chesstier.lessons.LessonMoment
import app.chesstier.lessons.LessonPieceHelp
import app.chesstier.insight.PieceType
import app.chesstier.ui.BoardColumn
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PromotionFlow
import app.chesstier.ui.PromotionPicker
import app.chesstier.ui.PromotionRequest
import app.chesstier.ui.kit.DsButton
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal const val PUZZLE_BOARD_TAG = "lesson-puzzle-board"

/** Plays the positions of one puzzle stop; the facade owns the progress, this screen only shows it. */
@Composable
fun LessonPuzzleScreen(facade: TrainingFacade, trail: TutorLessons, stop: Lesson, autoSolve: Boolean = false, onBack: () -> Unit) =
    ProvideLessonVoice(facade, trail) { LessonPuzzleBody(facade, trail, stop, onBack, autoSolve) }

@Composable
private fun LessonPuzzleBody(facade: TrainingFacade, trail: TutorLessons, stop: Lesson, onBack: () -> Unit, autoSolve: Boolean) {
    val lines = LocalLessonLines.current
    /** Tentativas nesta lição: faz a ajuda tocar de novo no segundo erro, que é o mesmo texto. */
    var attempts by remember(stop) { mutableStateOf(0) }
    /** The last wrong move (UCI): the king's "too far" line only follows a move that is far (AC-AUL-48, #994). */
    var lastMove by remember(stop) { mutableStateOf("") }
    val all by facade.tutorLessons.collectAsState()
    val progress = all.of(trail.tutorId)
    val run by facade.puzzleRun.collectAsState()
    val scope = rememberCoroutineScope()
    var unavailable by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    // Everything the screen remembers is keyed by the stop: nothing of one lesson survives into another (#493).
    var wrong by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf(false) }
    var solvedTo by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf<String?>(null) }
    // Until this stop's own position is mounted, a run left by the previous lesson must not be drawn.
    var mounted by remember(stop) { mutableStateOf(false) }
    val finished = progress.completed >= stop.number
    /** #704: a locked stop says so; "unavailable" is only for a stop that is open but whose pack or bank did not deliver. */
    var locked by remember(stop) { mutableStateOf(false) }
    /** #1023: true while this screen itself is between two positions ("Próxima posição" ended one and has not opened the next). */
    var advancing by remember(stop) { mutableStateOf(false) }
    /** #1023: true while the effect below is settling this stop; a missing run is then expected, not a dead end. */
    var working by remember(stop) { mutableStateOf(false) }
    /** Cold open: the puzzle bank is still loading, so "none available" would be premature. */
    var loading by remember(stop) { mutableStateOf(false) }
    // Opened already done = review (#512); finished while here = the completion screen (#531).
    val openedDone = remember { progress.completed >= stop.number }
    val completion by facade.lessonCompletion.collectAsState()
    val combo by facade.combo.collectAsState()
    val brilliant by facade.brilliant.collectAsState()
    /** Index of the position being redone (#512); null = not redoing. Redo is free practice: nothing is counted. */
    var redoIndex by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf<Int?>(null) }
    LaunchedEffect(stop, progress.completed, progress.positionsSolved, retry) {
        working = true
        try {
            locked = !finished && facade.isTrailStopLocked(stop, trail)
            if (!finished) {
                unavailable = false
                var ok = facade.ensureTrailPuzzle(stop, trail)
                // Cold open: the bank may still be loading; "no puzzle" only counts once the load has really ended.
                if (!ok && !locked && facade.puzzleBankLoading) {
                    loading = true
                    // A restart of this effect cancels the wait: "loading" must not outlive it (AC-AUL-36).
                    try { facade.awaitPuzzleBank() } finally { loading = false }
                    ok = facade.ensureTrailPuzzle(stop, trail)
                }
                unavailable = !ok
            }
            mounted = true
        } finally { working = false }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { facade.resetCombo(); scope.launch { facade.endPuzzle() } } }

    if (finished && !openedDone && redoIndex == null) {
        LessonCompleteScreen(
            lessonName = stop.name,
            elo = completion?.takeIf { it.number == stop.number && it.tutorId == trail.tutorId }?.elo,
            footer = (stop.number + 1).takeIf { it <= trail.lessons.size }
                ?.let { stringResource(Res.string.lesson_complete_next_unlocked, it) } ?: stringResource(Res.string.lesson_complete_all_done),
            onContinue = { facade.dismissLessonCompletion(); onBack() },
            tutorLine = lines.pick(stop.number, LessonMoment.CLOSE),
            stars = completion?.takeIf { it.number == stop.number && it.tutorId == trail.tutorId }?.stars ?: 0,
        )
        return
    }
    val total = (stop.kind as? LessonFormat.Puzzles)?.positions ?: 0
    BoardColumn(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), spacing = 8.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DsButton(stringResource(Res.string.lesson_back), onBack)
        }
        // Title and "Posição N de M" share one line, so Sarah can sit right under it (#647).
        @Composable fun TitleLine(counter: String? = null) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stop.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.ink))
            if (counter != null) Text(counter, Modifier.padding(start = 8.dp), color = ChessTier.colors.support)
        }
        if (finished && redoIndex == null) {
            TitleLine()
            TutorSays(lines.pick(stop.number, LessonMoment.REVIEW).orEmpty(), mood = Expression.WELCOMING)
            LessonDoneReview(
                onRedo = { scope.launch { unavailable = !facade.startLessonRedo(stop, trail, restart = true); wrong = false; solvedTo = null; redoIndex = 0 } },
                onBack = onBack,
            )
            return@BoardColumn
        }
        if (redoIndex != null) Text(stringResource(Res.string.lesson_redo_notice), color = ChessTier.colors.support)
        if (locked) {
            TitleLine()
            Text(stringResource(Res.string.lesson_puzzle_locked), Modifier.testTag("lesson-puzzle-locked"), color = ChessTier.colors.support)
            return@BoardColumn
        }
        // #1023: until the effect has settled this stop (pack read in flight), the screen says so instead of staying blank.
        if (loading || !mounted) {
            TitleLine()
            Text(stringResource(Res.string.lesson_puzzle_loading), Modifier.testTag("lesson-puzzle-loading"), color = ChessTier.colors.support)
            return@BoardColumn
        }
        // #1023: a run that vanished after the stop was opened (ended elsewhere) is the same dead end as an unopened pack:
        // same message, same button. Not while this screen is moving between positions or the effect is still settling.
        if (unavailable || (run == null && !advancing && !working)) {
            TitleLine()
            Text(stringResource(Res.string.lesson_puzzle_unavailable), Modifier.testTag("lesson-puzzle-unavailable"), color = ChessTier.colors.support)
            // Redo: the effect skips a done stop, so the retry reopens through the redo path (restart = false keeps the count and the stars).
            // The notice stays until the position opens; it is cleared only on success, so it never blinks.
            val onRetry = { if (redoIndex != null) scope.launch { if (facade.startLessonRedo(stop, trail, restart = false)) unavailable = false } else retry++ }
            DsButton(stringResource(Res.string.lesson_puzzle_retry), { onRetry() }, Modifier.testTag("lesson-puzzle-retry"))
            return@BoardColumn
        }
        val shown = redoIndex?.plus(1) ?: (progress.positionsSolved + if (run?.solved == true && mounted) 0 else 1)
        TitleLine(stringResource(Res.string.lesson_puzzle_counter, shown, total))
        val current = run?.takeIf { mounted } ?: return@BoardColumn
        val opening = rememberPuzzleOpening(current)
        val shownFen = opening.fenToShow(current.fen)
        val shownGame = remember(shownFen) { ChessGame.fromFen(shownFen) }
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        val startFen = remember(current.puzzleId) { current.fen }
        // The side comes from the run, fixed for the position: the live FEN flips once the solving move is played (#493).
        val white = current.userWhite
        // The pawn that reaches the last rank asks which piece: the answer can be a knight, never only a queen.
        val promotion = remember(current.fen) { PromotionFlow() }
        fun playMove(uci: String, to: String) {
            facade.cutSpeech("lance") // lance da pessoa: ação dela corta o que toca (#674)
            scope.launch {
                val attempt = facade.puzzleMove(uci)
                lastMove = uci
                wrong = attempt == PuzzleAttempt.Wrong
                attempts++
                if ((attempt as? PuzzleAttempt.Correct)?.solved == true) solvedTo = to
            }
        }
        val interaction = remember(current.fen, current.solved, opening.ready) {
            puzzleBoardInteraction(
                game, white, canMove = opening.ready && !current.solved,
                onPromotion = { from, to, choices -> promotion.begin(PromotionRequest(from, to, choices, white)) },
            ) { uci, to -> playMove(uci, to) }
        }
        // Debug launch `solve=1` (#678): the first position solves itself once its opening is done, so a script reaches "Próxima posição".
        var autoSolved by rememberSaveable(trail.tutorId, stop.number) { mutableStateOf(false) }
        // The effect stays in the composition while the flag flips, or setting it would cancel the solve in flight.
        if (autoSolve) {
            LaunchedEffect(current.puzzleId, opening.ready) {
                if (!opening.ready || autoSolved || current.solved) return@LaunchedEffect
                autoSolved = true
                facade.solveOpenPuzzle()?.let { solvedTo = it; wrong = false }
            }
        }
        val hint = current.hint
        val phase = rememberSolvePhase(current.solved, current.fen)
        val tableNotice by facade.puzzleTableNotice.collectAsState()
        val debugLine by facade.debugPuzzleLine.collectAsState()
        // Sarah fala a abertura, o acerto e a ajuda (catálogo, #623); o resto é estado da tela e só aparece no balão.
        val first = redoIndex == null && progress.positionsSolved == 0
        val solvedSeed = progress.positionsSolved + (redoIndex ?: 0)
        val hintLine = lessonPuzzleHint(current.hint)
        // AC-AUL-47: lessons that mix pieces explain the error with the piece of the position, not with the whole lesson line.
        val helpPiece = (stop.kind as? LessonFormat.Puzzles)?.let { LessonPieceHelp.forPiece(it.theme, current.expectedPiece) }
        val pieceHelp = helpPiece?.let { stringResource(pieceMissRes(it, attempts, LessonPieceHelp.isFarMove(lastMove))) }
        val (message, mood, aloud, detail) = when {
            current.solved && debugLine != null -> Bubble(requireNotNull(debugLine), Expression.CELEBRATING, true) // atalho de debug `fala=longa` (AC-VOZ-05)
            current.solved -> Bubble(
                lines.pick(stop.number, LessonMoment.RIGHT, solvedSeed)
                    ?: stringResource(if (phase == SolvePhase.CELEBRATING) Res.string.solve_bubble else Res.string.lesson_puzzle_right),
                Expression.CELEBRATING, true,
            )
            tableNotice == PuzzleTableNotice.SET_UP -> Bubble(stringResource(Res.string.lesson_puzzle_table_setup), Expression.NEUTRAL, false)
            tableNotice == PuzzleTableNotice.UNDO -> Bubble(stringResource(Res.string.lesson_puzzle_table_undo), Expression.NEUTRAL, false)
            tableNotice == PuzzleTableNotice.PLAY_REPLY -> Bubble(stringResource(Res.string.lesson_puzzle_table_reply), Expression.NEUTRAL, false)
            wrong -> Bubble(pieceHelp ?: lines.pick(stop.number, LessonMoment.HELP) ?: stringResource(Res.string.lesson_puzzle_wrong), Expression.WORRIED, true)
            hintLine != null -> Bubble(lines.pick(stop.number, LessonMoment.HINT) ?: hintLine.spoken, Expression.NEUTRAL, true, hintLine.detail) // a dica na voz do tutor, se o catálogo tem; o detalhe silencioso segue sendo da tela
            // Catálogo ainda carregando: balão vazio (só o retrato), nunca o "Sua vez" que a abertura trocaria um instante depois.
            first && !LocalLessonLinesLoaded.current -> Bubble("", Expression.WELCOMING, true)
            first -> lines.pick(stop.number, LessonMoment.OPEN)
                ?.let { Bubble(it, Expression.WELCOMING, true) }
                ?: Bubble(stringResource(Res.string.lesson_puzzle_prompt), Expression.NEUTRAL, true)
            else -> Bubble(stringResource(Res.string.lesson_puzzle_prompt), Expression.NEUTRAL, true)
        }
        // A próxima fala (acerto, ajuda, revisão) já vai para o disco enquanto a atual toca (#650).
        val voice = LocalLessonVoice.current
        LaunchedEffect(stop.number, solvedSeed) {
            voice?.preload?.invoke(
                listOfNotNull(
                    lines.pick(stop.number, LessonMoment.RIGHT, solvedSeed),
                    lines.pick(stop.number, LessonMoment.HELP),
                    lines.pick(stop.number, LessonMoment.REVIEW),
                ),
            )
        }
                TutorSays(message, mood = mood, speak = aloud, replay = attempts, detail = detail)
        Box(Modifier.board()) {
        ChessBoardView(
            placement = shownGame.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = opening.highlight(current.fen, startFen)?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
            hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
            flashSquares = (hint as? PuzzleHint.FromSquare)?.let { setOf(it.square) } ?: emptySet(),
            interaction = interaction,
            modifier = Modifier.fillMaxWidth().testTag(PUZZLE_BOARD_TAG),
            solvedSquare = solvedTo.takeIf { current.solved },
        )
        // AC-TRE-26/27: indicadores em sobreposição no canto do tabuleiro; não disputam espaço com o título nem movem o layout.
        Row(Modifier.align(Alignment.TopEnd).testTag(PUZZLE_INDICATORS_TAG), verticalAlignment = Alignment.CenterVertically) {
            ComboBadge(combo)
            BrilliantBanner(brilliant?.seq)
        }
        promotion.pending?.let { request ->
            PromotionPicker(
                request,
                onPick = { piece -> promotion.pick(piece)?.let { playMove(it.from + it.to + it.promotion, it.to) } },
                onCancel = promotion::cancel,
                modifier = Modifier.matchParentSize(),
            )
        }
        }
        if (phase == SolvePhase.READY) {
            DsButton(
                stringResource(Res.string.lesson_puzzle_next),
                {
                    facade.cutSpeech("proxima-posicao") // próxima posição: ação da pessoa corta (#674)
                    scope.launch {
                        advancing = true
                        try {
                            facade.endPuzzle()
                            wrong = false
                            solvedTo = null
                            val redo = redoIndex
                            when {
                                redo == null -> unavailable = !facade.startTrailPuzzle(stop, trail)
                                redo + 1 >= total -> redoIndex = null // last position: back to the review state
                                else -> { unavailable = !facade.startLessonRedo(stop, trail, restart = false); redoIndex = redo + 1 }
                            }
                        } finally { advancing = false }
                    }
                },
                Modifier.fillMaxWidth(),
                primary = true,
            )
        } else if (!current.solved) {
            DsButton(stringResource(Res.string.lesson_puzzle_hint), { if (opening.ready) { facade.cutSpeech("dica"); scope.launch { facade.puzzleHintOnTable() } } }, Modifier.fillMaxWidth())
        }
    }
}

/**
 * The touch path of a puzzle board: picks the player's pieces, offers the legal targets and hands the chosen move over as UCI.
 * A pawn reaching the last rank goes to [onPromotion] so the player picks the piece (a puzzle's answer can be a knight).
 */
internal const val PUZZLE_INDICATORS_TAG = "lesson-puzzle-indicators"

internal fun puzzleBoardInteraction(
    game: ChessGame, white: Boolean, canMove: Boolean,
    onPromotion: (from: String, to: String, choices: List<Char>) -> Unit,
    submit: (uci: String, to: String) -> Unit,
) = BoardInteraction(
    canPick = { sq -> canMove && game.pieceAt(sq)?.let { it.isUpperCase() == white } == true },
    targetsFrom = { sq -> game.legalMoves().filter { it.from == sq }.map { it.to }.toSet() },
    onMove = { from, to ->
        val choices = game.promotionChoices(from, to)
        if (choices.isEmpty()) submit(from + to, to) else onPromotion(from, to, choices)
    },
)

/** A done lesson opens here, never empty: it can be redone as free practice or left (#512). */
@Composable
internal fun LessonDoneReview(onRedo: () -> Unit, onBack: () -> Unit) {
    Text(stringResource(Res.string.lesson_done_review_title), style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.ink))
    Text(stringResource(Res.string.lesson_redo_notice), color = ChessTier.colors.support)
    DsButton(stringResource(Res.string.lesson_redo), onRedo, Modifier.fillMaxWidth(), primary = true)
    DsButton(stringResource(Res.string.lesson_back_to_lessons), onBack, Modifier.fillMaxWidth())
}

/** The error line of [piece] (two variants, alternating by attempt); the strings are the ones of the "Primeiros passos" challenges. */
internal fun pieceMissRes(piece: PieceType, attempt: Int, far: Boolean = true): org.jetbrains.compose.resources.StringResource = if (piece == PieceType.KING && !far) {
    if (attempt % 2 == 0) Res.string.fs_challenge_line_miss_king_near_1 else Res.string.fs_challenge_line_miss_king_near_2
} else if (attempt % 2 == 0) when (piece) {
    PieceType.ROOK -> Res.string.fs_challenge_line_miss_rook_1
    PieceType.BISHOP -> Res.string.fs_challenge_line_miss_bishop_1
    PieceType.QUEEN -> Res.string.fs_challenge_line_miss_queen_1
    PieceType.KNIGHT -> Res.string.fs_challenge_line_miss_knight_1
    PieceType.KING -> Res.string.fs_challenge_line_miss_king_1
    PieceType.PAWN -> Res.string.fs_challenge_line_miss_pawn_1
} else when (piece) {
    PieceType.ROOK -> Res.string.fs_challenge_line_miss_rook_2
    PieceType.BISHOP -> Res.string.fs_challenge_line_miss_bishop_2
    PieceType.QUEEN -> Res.string.fs_challenge_line_miss_queen_2
    PieceType.KNIGHT -> Res.string.fs_challenge_line_miss_knight_2
    PieceType.KING -> Res.string.fs_challenge_line_miss_king_2
    PieceType.PAWN -> Res.string.fs_challenge_line_miss_pawn_2
}
