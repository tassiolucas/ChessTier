package app.chesstier.ui.lessons

import app.chesstier.coach.reaction.Expression
import app.chesstier.ui.BoardColumn
import app.chesstier.ui.SolvePhase
import app.chesstier.ui.rememberSolvePhase
import app.chesstier.resources.solve_bubble
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.testTag
import app.chesstier.ui.PromotionFlow
import app.chesstier.ui.PromotionPicker
import app.chesstier.ui.PromotionRequest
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
import app.chesstier.lessons.LessonMoment
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PlatformBackHandler
import app.chesstier.ui.kit.DsButton
import androidx.compose.foundation.border
import app.chesstier.mistakes.MistakeEntry
import app.chesstier.mistakes.MistakeLog
import app.chesstier.mistakes.MistakeThemes
import app.chesstier.mistakes.ThemeGroup
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.academy.TouchedSelection
import app.chesstier.navigation.Destination
import app.chesstier.mistakes.MistakeOriginLabel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Treino livre (#569): reviews the positions the player got wrong anywhere in the app, in spaced repetition. Each position says where
 * it came from and its theme; a right answer on a new day moves it along, a wrong one starts it over. Never touches lesson progress.
 */
internal const val REVIEW_BOARD_TAG = "review-board"

internal const val THEME_LIST_TAG = "mistake-themes"
internal const val REVIEW_ALL_TAG = "mistake-review-all"
internal fun themeRowTag(theme: String) = "mistake-theme:${MistakeThemes.keyOf(theme)}"

/**
 * Treino livre opens on the player's mistakes grouped by theme (#694); a theme (or "Revisar tudo") starts the review of its due
 * positions, and when they run out the screen comes back to the list. Without any mistake it explains the feature (#569).
 */
@Composable
fun MistakeReviewScreen(
    facade: TrainingFacade, onBack: () -> Unit, onPlay: () -> Unit, startReviewing: Boolean = false, onSessionStep: (() -> Unit)? = null,
    /** Subjects the player touched and does not master (#467), under the mistakes; null keeps the screen as it was. */
    topics: TouchedSelection? = null, onOpenTopic: (Destination.FullScreen) -> Unit = {},
) =
    ProvideLessonVoice(facade) {
        val log by facade.mistakes.collectAsState()
        // false = on the list; true = reviewing [theme] (null = every theme). Saved so a rotation keeps the place.
        var reviewing by rememberSaveable { mutableStateOf(startReviewing) }
        var theme by rememberSaveable { mutableStateOf<String?>(null) }
        // Voltar (the button and the system Back) in the middle of a theme goes to the list, not out of Treino livre.
        val scope = rememberCoroutineScope()
        // The screen (not the body being left) closes the open position: the body's own cleanup can be cancelled with it (AC-TRE-16).
        val toList = { reviewing = false; scope.launch { facade.endPuzzle() }; Unit }
        PlatformBackHandler(enabled = reviewing) { toList() }
        if (reviewing) MistakeReviewBody(facade, theme, onBack = if (onSessionStep != null) onBack else toList, onPlay, onListDone = if (onSessionStep != null) onBack else toList, onSessionStep = onSessionStep)
        else MistakeThemesScreen(facade, log, onBack, onPlay, topics, onOpenTopic) { picked -> theme = picked; reviewing = true }
    }

@Composable
private fun MistakeThemesScreen(
    facade: TrainingFacade, log: MistakeLog, onBack: () -> Unit, onPlay: () -> Unit,
    topics: TouchedSelection?, onOpenTopic: (Destination.FullScreen) -> Unit, onPick: (String?) -> Unit,
) {
    val groups = remember(log) { facade.mistakeThemes() }
    BoardColumn(Modifier.padding(16.dp)) {
        DsButton(stringResource(Res.string.lesson_back), onBack)
        Text(stringResource(Res.string.review_title), style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        val hasTopics = topics?.isEmpty == false
        if (groups.isEmpty()) {
            if (hasTopics) TouchedTopicsSection(checkNotNull(topics), onOpenTopic)
            MistakeReviewEmpty(hasPending = log.pending.isNotEmpty(), onPlay = onPlay, hasTopics = hasTopics)
        } else {
            // Fala do catálogo da Sarah (sarah.opening-lines.07); sem áudio gravado, o balão mostra só o texto.
            TutorSays(stringResource(Res.string.mistake_themes_bubble), speak = false)
            MistakeThemeList(groups, onPick)
            if (groups.sumOf { it.due } == 0) MistakeReviewEmpty(hasPending = true, onPlay = onPlay)
            if (hasTopics) TouchedTopicsSection(checkNotNull(topics), onOpenTopic)
        }
    }
}

/** One row per theme, "n para revisar" or "Em dia ✓", and "Revisar tudo" when anything is due. */
@Composable
fun MistakeThemeList(groups: List<ThemeGroup>, onPick: (String?) -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val totalDue = groups.sumOf { it.due }
    Column(modifier.fillMaxWidth().testTag(THEME_LIST_TAG), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.mistake_themes_title), style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
        for (group in groups) {
            val due = group.due > 0
            Row(
                Modifier.fillMaxWidth().testTag(themeRowTag(group.theme)).border(1.dp, colors.ink.copy(alpha = 0.2f))
                    .then(if (due) Modifier.clickable { onPick(group.theme) } else Modifier)
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(group.theme, color = colors.ink, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(Res.string.mistake_theme_row_total, group.pending), color = colors.support, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    stringResource(if (due) Res.string.mistake_theme_due else Res.string.mistake_theme_up_to_date, group.due),
                    color = if (due) colors.ink else colors.support, style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        if (totalDue > 0) DsButton(stringResource(Res.string.mistake_review_all, totalDue), { onPick(null) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(REVIEW_ALL_TAG), primary = true)
    }
}

@Composable
private fun MistakeReviewBody(facade: TrainingFacade, theme: String?, onBack: () -> Unit, onPlay: () -> Unit, onListDone: () -> Unit, onSessionStep: (() -> Unit)? = null) {
    val lines = LocalLessonLines.current
    var attempts by remember { mutableStateOf(0) }
    val run by facade.puzzleRun.collectAsState()
    val log by facade.mistakes.collectAsState()
    val scope = rememberCoroutineScope()
    var wrong by remember { mutableStateOf(false) }
    var solvedTo by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (!facade.openMistakeReview(theme)) onListDone() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    BoardColumn(Modifier.padding(16.dp)) {
        DsButton(stringResource(Res.string.lesson_back), onBack)
        Text(stringResource(Res.string.review_title), style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.ink))
        val current = run ?: return@BoardColumn
        val opening = rememberPuzzleOpening(current)
        val shownFen = opening.fenToShow(current.fen)
        val shownGame = remember(shownFen) { ChessGame.fromFen(shownFen) }
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        val startFen = remember(current.puzzleId) { current.fen }
        val white = game.fen().split(' ').getOrNull(1) != "b"
        // The pawn that reaches the last rank asks which piece: the answer can be a knight or a rook (#667).
        val promotion = remember(current.fen) { PromotionFlow() }
        fun playMove(uci: String, to: String) {
            facade.cutSpeech("lance") // lance da pessoa corta o que toca (#674)
            scope.launch {
                val attempt = facade.puzzleMove(uci)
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
        facade.reviewedMistake()?.let { MistakeOriginCard(it) }
        val hint = current.hint
        val phase = rememberSolvePhase(current.solved, current.fen)
        Box(Modifier.board()) {
            ChessBoardView(
                placement = shownGame.placement,
                userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
                orientation = null,
                highlight = opening.highlight(current.fen, startFen)?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
                hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
                flashSquares = (hint as? PuzzleHint.FromSquare)?.let { setOf(it.square) } ?: emptySet(),
                interaction = interaction,
                modifier = Modifier.fillMaxWidth().testTag(REVIEW_BOARD_TAG),
                solvedSquare = solvedTo.takeIf { current.solved },
            )
            promotion.pending?.let { request ->
                PromotionPicker(
                    request,
                    onPick = { piece -> promotion.pick(piece)?.let { playMove(it.from + it.to + it.promotion, it.to) } },
                    onCancel = promotion::cancel,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        // Falas gerais da Sarah (#623): a revisão não é de uma lição só. O resto é estado da tela.
        val hintLine = lessonPuzzleHint(current.hint)
        val (message, mood, aloud, detail) = when {
            current.solved -> Bubble(
                lines.pick(0, LessonMoment.RIGHT, log.pending.size) ?: stringResource(if (phase == SolvePhase.CELEBRATING) Res.string.solve_bubble else Res.string.lesson_puzzle_right),
                Expression.CELEBRATING, true,
            )
            wrong -> Bubble(lines.pick(0, LessonMoment.HELP) ?: stringResource(Res.string.lesson_puzzle_wrong), Expression.WORRIED, true)
            hintLine != null -> Bubble(hintLine.spoken, Expression.NEUTRAL, true, hintLine.detail)
            else -> Bubble(stringResource(Res.string.lesson_puzzle_prompt), Expression.NEUTRAL, true)
        }
        TutorSays(message, mood = mood, speak = aloud, replay = attempts, detail = detail)
        if (phase == SolvePhase.READY && onSessionStep != null) {
            // #951 (AC-TRE-19): dentro do Treino de hoje o passo é UMA posição; ao acertar, volta para a sessão.
            DsButton(stringResource(Res.string.today_review_continue), { scope.launch { facade.endPuzzle(); onSessionStep() } }, Modifier.fillMaxWidth().testTag("today-review-continue"), primary = true)
        } else if (phase == SolvePhase.READY) {
            DsButton(
                stringResource(Res.string.lesson_puzzle_next),
                { facade.cutSpeech("proxima-posicao"); scope.launch { val seen = facade.reviewedMistake()?.id; facade.endPuzzle(); wrong = false; solvedTo = null; if (!facade.startMistakeReview(skip = seen, theme = theme)) onListDone() } },
                Modifier.fillMaxWidth(), primary = true,
            )
        } else {
            DsButton(stringResource(Res.string.lesson_puzzle_hint), { if (opening.ready) { facade.cutSpeech("dica"); facade.puzzleHint() } }, Modifier.fillMaxWidth())
        }
    }
}

/** Where the position came from, its theme and how far it is from being learned. */
@Composable
fun MistakeOriginCard(entry: MistakeEntry, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxWidth().border(1.dp, colors.ink.copy(alpha = 0.2f)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(mistakeOriginText(entry), color = colors.ink, style = MaterialTheme.typography.titleSmall)
        Text(stringResource(Res.string.mistake_theme, entry.theme), color = colors.support)
        Text(stringResource(Res.string.mistake_progress, entry.correctDays.size, entry.required), color = colors.support)
        if (entry.misses > 1) Text(stringResource(Res.string.mistake_repeated, entry.misses), color = colors.support)
    }
}

@Composable
private fun mistakeOriginText(entry: MistakeEntry): String = when (entry.origin) {
    MistakeOrigin.GAME, MistakeOrigin.FREE_GAME -> MistakeOriginLabel.of(entry.origin, entry.source)
    MistakeOrigin.LESSON -> if (entry.source.isBlank()) stringResource(Res.string.mistake_origin_lesson_plain) else stringResource(Res.string.mistake_origin_lesson, entry.source)
    MistakeOrigin.PUZZLE -> stringResource(Res.string.mistake_origin_puzzle)
    MistakeOrigin.OPENING -> stringResource(Res.string.mistake_origin_opening, entry.source)
    MistakeOrigin.TACTICS -> stringResource(Res.string.mistake_origin_tactics, entry.source)
}

/** Nothing to review: either no mistake was recorded yet (explains the feature) or today's queue is done. */
@Composable
fun MistakeReviewEmpty(hasPending: Boolean, onPlay: () -> Unit, modifier: Modifier = Modifier, hasTopics: Boolean = false) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (hasPending) Res.string.mistake_empty_done_title else Res.string.mistake_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.ink),
        )
        Text(
            stringResource(if (hasPending) Res.string.mistake_empty_done_body else if (hasTopics) Res.string.mistake_empty_body_topics else Res.string.mistake_empty_body),
            color = ChessTier.colors.support,
        )
        DsButton(stringResource(Res.string.mistake_empty_play), onPlay, Modifier.fillMaxWidth(), primary = true)
    }
}
