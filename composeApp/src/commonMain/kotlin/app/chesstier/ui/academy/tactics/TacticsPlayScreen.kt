package app.chesstier.ui.academy.tactics

import app.chesstier.ui.BoardColumn
import app.chesstier.ui.BoardColumnScope
import app.chesstier.ui.SolvePhase
import app.chesstier.ui.rememberSolvePhase
import app.chesstier.resources.solve_bubble
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import app.chesstier.coach.reaction.Expression
import app.chesstier.ui.lessons.TutorSays
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.ui.academy.RecordResume
import app.chesstier.academy.tactics.CycleRun
import app.chesstier.academy.tactics.Glicko2Rating
import app.chesstier.academy.tactics.TacticsRun
import app.chesstier.academy.tactics.TacticsSelector
import app.chesstier.academy.tactics.TacticsState
import app.chesstier.chess.ChessGame
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.game.PlayerColor
import app.chesstier.platform.currentTimeMillis
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.resources.*
import app.chesstier.ui.PromotionFlow
import app.chesstier.ui.PromotionPicker
import app.chesstier.ui.PromotionRequest
import app.chesstier.ui.lessons.puzzleBoardInteraction
import androidx.compose.ui.platform.testTag
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.DsButton
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private const val THEME_SESSION_SIZE = 10
private const val MS_PER_DAY = 86_400_000L

/** Test hook (#682): pins the day of the daily puzzle so the print gate is the same on every date; null (production) = today. */
val LocalDailyEpochDay = androidx.compose.runtime.staticCompositionLocalOf<Long?> { null }
private const val REVEAL_STEP_MS = 700L

/** Formats seconds as m:ss. */
@Composable
fun clockText(seconds: Int): String = stringResource(Res.string.academy_tactics_clock, seconds / 60, seconds % 60)

/**
 * What a tactics screen keeps outside the composition (#619): the loaded pool, its progress, the run and the UI state.
 * An Activity recreation (font scale, theme, language, a rotation the manifest does not absorb) drops the composition, not this.
 * One entry only, keyed by the token the screen saves: opening another session replaces it, so a new entry never resumes an old run.
 */
class TacticsPlaySessions(private val scope: CoroutineScope = app.chesstier.platform.backgroundScope(Dispatchers.Default)) {
    class Entry internal constructor(val token: String) {
        // Flows, not snapshot state: the load runs off Main and the screen collects inside its own composition, so the
        // result reaches it even when no global snapshot notification does (it did not in the landscape screenshot run).
        internal val poolFlow = MutableStateFlow<List<LessonPosition>?>(null)
        internal val progressFlow = MutableStateFlow(0 to 0)
        internal val held = PlayHeld()
        internal var job: Job? = null
    }

    private var current: Entry? = null

    /** The entry of [token], created (and its load started in this scope, not in the composition) when it is the first time. */
    fun enter(token: String, load: suspend (LoadProgress) -> List<LessonPosition>): Entry {
        current?.takeIf { it.token == token }?.let { return it }
        current?.job?.cancel()
        val entry = Entry(token)
        current = entry
        entry.job = scope.launch { entry.poolFlow.value = load { done, total -> entry.progressFlow.value = done to total } }
        return entry
    }

    companion object { val shared = TacticsPlaySessions() }
}

/** Plays a tactics session: [mode] is `theme:<key>`, `daily` or `cycle`. The facade store keeps rating, solved and cycles. */
@Composable
fun TacticsPlayScreen(
    facade: TrainingFacade,
    mode: String,
    onBack: () -> Unit,
    pools: TacticsPool = TacticsPool.shared,
    sessions: TacticsPlaySessions = TacticsPlaySessions.shared,
) {
    // Saved with the instance state: a recreation finds the same entry, a new visit gets a new one (the seed of the session).
    val pinnedDay = LocalDailyEpochDay.current
    val token = rememberSaveable(mode) { "$mode#${Random.nextLong()}" }
    val entry = sessions.enter(token) { onProgress ->
        when {
            mode == "daily" -> listOfNotNull(pools.daily(pinnedDay ?: facade.engagement.today(), facade.tankElo(), facade.tacticsStore.load().solved, onProgress)) // #951: o dia do aparelho, o mesmo do Treino de hoje; AC-TRE-29/AC-ACA-20: no nível do Elo
            mode == "cycle" -> pools.cycle(onProgress)
            else -> pools.load(mode.takeIf { it.startsWith("theme:") }?.removePrefix("theme:"), onProgress)
        }
    }
    val loaded = entry.poolFlow.collectAsState().value
    if (loaded == null) BoardColumn(Modifier.padding(16.dp)) {
        val (done, total) = entry.progressFlow.collectAsState().value
        Text(
            if (total > 0) stringResource(Res.string.academy_tactics_play_loading_progress, done, total) else stringResource(Res.string.academy_tactics_play_loading),
            color = ChessTier.colors.support,
        )
    }
    else TacticsPlayContent(facade, mode, loaded, onBack, entry.held)
}

internal const val TACTICS_BOARD_TAG = "tactics-board"

/** Screen state that is not the run: it must outlive [BoardColumn] switching between its portrait and landscape trees. */
internal class PlayUi {
    var tick by mutableStateOf(0)
    var revealedMoves by mutableStateOf(0)
}

/** The run and its UI state, kept by [TacticsPlaySessions] across recreations; empty until the first composition builds the run. */
internal class PlayHeld {
    var run: TacticsRun? = null
    val ui = PlayUi()
}

/**
 * The session over an already loaded [pool] (the part of the screen that does not wait for the bank; tests give it a small one).
 * The run and the UI state are held here, above [BoardColumn]: rotating swaps the column's two trees, which drops what is remembered below it (#619).
 */
@Composable
internal fun TacticsPlayContent(facade: TrainingFacade, mode: String, pool: List<LessonPosition>, onBack: () -> Unit, held: PlayHeld = remember { PlayHeld() }) {
    val isTheme = mode.startsWith("theme:")
    val themeNames = TacticsCatalog.themes.associate { it.key to tacticsThemeText(it.key, "name") }
    val tacticsLabel = stringResource(Res.string.mistake_theme_tactics)
    val sourceLabel = if (isTheme) tacticsThemeText(mode.removePrefix("theme:"), "name") else stringResource(Res.string.academy_resume_tactics_cycle_title)
    val onMiss: (String, String, Set<String>) -> Unit = { fen, best, themes ->
        facade.reportMistake(MistakeOrigin.TACTICS, fen, best, sourceLabel, themes.firstNotNullOfOrNull { themeNames[it] } ?: tacticsLabel)
    }
    // The retained run wins; the saved snapshot only rebuilds it when the process died (#619). The snapshot lists the picked ids, so the set is never drawn again.
    rememberSaveable(mode, saver = heldSaver(held, pool, onMiss)) { held }
    val run = held.run ?: run {
        val state = facade.tacticsStore.load()
        TacticsRun(pickPositions(mode, pool, state, state.ratingFor(facade.tankElo())), state.ratingFor(facade.tankElo()), currentTimeMillis(), state.woodpecker.nextCycle, onMiss)
    }.also { held.run = it }
    val ui = held.ui
    BoardColumn(Modifier.padding(16.dp)) { Session(facade, mode, run, ui, onBack) }
}

/** The positions of the session: the daily puzzle, the fixed cycle set, or the theme's pick for the current rating. */
private fun pickPositions(mode: String, pool: List<LessonPosition>, state: TacticsState, rating: Glicko2Rating): List<LessonPosition> = when {
    mode == "daily" || mode == "cycle" -> pool // already the day's puzzle / the cycle's set (the pool picks by index, #610)
    mode.startsWith("theme:") ->
        TacticsSelector.select(pool, mode.removePrefix("theme:"), rating.rating.roundToInt(), state.solved).take(THEME_SESSION_SIZE)
    else -> emptyList()
}

/** Saves the held run as its [TacticsRun.snapshot]; restoring fills the held run only when nothing was retained. */
private fun heldSaver(held: PlayHeld, pool: List<LessonPosition>, onMiss: (String, String, Set<String>) -> Unit): Saver<PlayHeld, String> =
    Saver(
        save = { it.run?.snapshot },
        restore = { snapshot -> held.also { if (it.run == null) it.run = TacticsRun.restore(snapshot, pool, onMiss) } },
    )

@Composable
private fun BoardColumnScope.Session(facade: TrainingFacade, mode: String, run: TacticsRun, ui: PlayUi, onBack: () -> Unit) {
    val isTheme = mode.startsWith("theme:")
    val positions = run.positions
    if (positions.isEmpty()) {
        Text(stringResource(Res.string.academy_tactics_play_empty), color = ChessTier.colors.support)
        DsButton(stringResource(Res.string.academy_tactics_back), onBack, Modifier.fillMaxWidth())
        return
    }
    RecordResume(
        remember(facade) { app.chesstier.ui.academy.ResumeTarget(facade.tacticsArea, facade.academyStore) }, mode,
        if (isTheme) tacticsThemeText(mode.removePrefix("theme:"), "name") else stringResource(Res.string.academy_resume_tactics_cycle_title),
        stringResource(if (isTheme) Res.string.academy_resume_tactics_theme else Res.string.academy_resume_tactics_cycle),
    )
    val doneText = stringResource(Res.string.academy_tactics_play_done)

    fun persist() {
        var state = facade.tacticsStore.load().copy(rating = run.rating)
        val themesById = positions.associate { it.id to it.themes }
        state = run.results.filter { it.second }.fold(state) { acc, (id, _) -> acc.withSolved(id, themesById[id].orEmpty()) }
        facade.tacticsStore.save(state)
    }

    val themeName = if (isTheme) tacticsThemeText(mode.removePrefix("theme:"), "name") else ""
    val themeDef = if (isTheme) tacticsThemeText(mode.removePrefix("theme:"), "def") else ""
    val current = run.current
    val version = ui.tick
    if (current == null) {
        val clean = run.results.count { it.second }
        val seconds = remember { ((currentTimeMillis() - run.startedAt) / 1000).toInt() }
        // After a recreation the cycle may already be in the store: it is not recorded twice.
        val before = remember { facade.tacticsStore.load().woodpecker }
        val already = before.runs.firstOrNull { it.number == run.cycleNumber }
        val after = remember { if (already != null) before else before.record(CycleRun(run.cycleNumber, seconds, clean, positions.size)) }
        // AC-TRE-24: cada puzzle resolvido limpo paga XP, uma vez só por rodada (a tela pode ser recriada).
        var xpPaid by androidx.compose.runtime.saveable.rememberSaveable(run.cycleNumber, mode) { androidx.compose.runtime.mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (!xpPaid) { xpPaid = true; facade.onPuzzlesSolved(clean) }
            persist()
            if (mode == "daily") facade.engagement.stepDone(app.chesstier.engagement.StepKind.PUZZLE) // AC-TRE-19: terminar o Puzzle do dia fecha o passo
            if (mode == "cycle" && after != before) facade.tacticsStore.save(facade.tacticsStore.load().copy(woodpecker = after))
        }
        val cycleMessage = if (mode == "cycle") {
            if (already != null || after != before)
                stringResource(Res.string.academy_tactics_cycle_done_ok, run.cycleNumber, clockText(already?.seconds ?: seconds), clockText(after.targetSeconds ?: 0))
            else stringResource(Res.string.academy_tactics_cycle_done_retry)
        } else null
        if (isTheme) Text(themeName, style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 24.sp))
        Text(doneText, style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 24.sp))
        Text(stringResource(Res.string.academy_tactics_play_done_clean, clean, positions.size), color = ChessTier.colors.ink)
        Text(stringResource(Res.string.academy_tactics_play_done_rating, run.rating.rating.roundToInt()), color = ChessTier.colors.ink)
        cycleMessage?.let { Text(it, color = ChessTier.colors.accent) }
        DsButton(stringResource(Res.string.academy_tactics_back), onBack, Modifier.fillMaxWidth(), primary = true)
        return
    }
    val game = remember(current.fen(), version) { ChessGame.fromFen(current.fen()) }
    // The side comes from the puzzle, fixed for the whole run: the live FEN flips once the solving move is played (#493, AC-TRE-18).
    val white = current.playerIsWhite
    if (isTheme) {
        // Theme lesson = the tutor's challenge layout (AC-TRE-18): title and "Posição N de M" on one line, then Sarah, board, "Dica".
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(themeName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.ink))
            Text(stringResource(Res.string.lesson_puzzle_counter, run.results.size + 1, positions.size), Modifier.padding(start = 8.dp), color = ChessTier.colors.support)
        }
    } else {
        Text(stringResource(Res.string.academy_tactics_play_progress, run.results.size + 1, positions.size), color = ChessTier.colors.support)
    }
    val hint = run.shownHint
    val revealed = run.revealed
    // "Ver a solução": the line plays on the board, one move at a time, and waits for Next (#619).
    LaunchedEffect(current, revealed) {
        if (!revealed) ui.revealedMoves = 0
        else for (i in ui.revealedMoves until run.solutionLine.size) { delay(REVEAL_STEP_MS); ui.revealedMoves = i + 1 }
    }
    val lineShown = revealed && ui.revealedMoves >= run.solutionLine.size
    val board = remember(game, revealed, ui.revealedMoves) {
        if (!revealed) game else game.copy().also { g -> run.solutionLine.take(ui.revealedMoves).forEach { g.applyMove(it) } }
    }
    val phase = rememberSolvePhase(current.isSolved, current)
    // The pawn that reaches the last rank asks which piece: the answer can be a knight or a rook, never only a queen (#667).
    val promotion = remember(current.fen(), version) { PromotionFlow() }
    fun play(move: app.chesstier.chess.Move) {
        run.attempt(move)
        ui.tick++
    }
    val interaction = remember(current.fen(), current.isSolved, revealed, version) {
        puzzleBoardInteraction(
            game, white, canMove = !current.isSolved && !revealed,
            onPromotion = { from, to, choices -> promotion.begin(PromotionRequest(from, to, choices, white)) },
        ) { uci, _ -> app.chesstier.chess.Move.fromUci(uci)?.let(::play) }
    }
    val message = when {
        current.isSolved && phase == SolvePhase.CELEBRATING -> stringResource(Res.string.solve_bubble)
        current.isSolved -> stringResource(Res.string.academy_tactics_play_right)
        revealed -> stringResource(if (lineShown) Res.string.academy_tactics_play_solution_done else Res.string.academy_tactics_play_solution_showing)
        run.missed -> stringResource(Res.string.academy_tactics_play_wrong)
        hint is PuzzleHint.FullMove -> stringResource(Res.string.academy_tactics_play_hint_move, hint.move.from, hint.move.to)
        hint is PuzzleHint.FromSquare -> stringResource(Res.string.academy_tactics_play_hint_piece, hint.square)
        isTheme && run.results.isEmpty() -> themeDef
        else -> stringResource(Res.string.academy_tactics_play_prompt)
    }
    val mood = when {
        current.isSolved && phase == SolvePhase.CELEBRATING -> Expression.CELEBRATING
        current.isSolved -> Expression.CELEBRATING
        run.missed -> Expression.WORRIED
        else -> Expression.NEUTRAL
    }
    if (isTheme) TutorSays(message, mood = mood, speak = false)
    Box(Modifier.board()) {
        ChessBoardView(
            placement = board.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = null,
            hintSquare = when (hint) {
                is PuzzleHint.FromSquare -> hint.square
                is PuzzleHint.FullMove -> hint.move.from
                else -> null
            },
            arrows = (hint as? PuzzleHint.FullMove)?.let { listOf(BoardArrow(it.move.from, it.move.to, ArrowStyle.HINT)) }.orEmpty(),
            interaction = interaction,
            modifier = Modifier.fillMaxWidth().testTag(TACTICS_BOARD_TAG),
            solvedSquare = run.solvedSquare.takeIf { current.isSolved },
        )
        promotion.pending?.let { request ->
            PromotionPicker(
                request,
                onPick = { piece -> promotion.pick(piece)?.let(::play) },
                onCancel = promotion::cancel,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
    if (!isTheme) Text(message, color = ChessTier.colors.ink)
    if (phase == SolvePhase.READY || lineShown) {
        DsButton(stringResource(Res.string.academy_tactics_play_next), { run.advance(); persist(); ui.tick++ }, Modifier.fillMaxWidth(), primary = true)
    } else if (!current.isSolved && !revealed) {
        DsButton(stringResource(Res.string.academy_tactics_play_hint), { run.hint(); ui.tick++ }, Modifier.fillMaxWidth())
        DsButton(stringResource(Res.string.academy_tactics_play_give_up), { run.showSolution(); ui.tick++ }, Modifier.fillMaxWidth())
    }
}
