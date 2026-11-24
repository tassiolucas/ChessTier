package app.chesstier.ui.academy.tactics

import app.chesstier.ui.SolvePhase
import app.chesstier.ui.rememberSolvePhase
import app.chesstier.resources.solve_bubble
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.ui.academy.RecordResume
import app.chesstier.academy.tactics.CycleRun
import app.chesstier.academy.tactics.TacticsRun
import app.chesstier.academy.tactics.TacticsSelector
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.platform.currentTimeMillis
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.resources.*
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.DsButton
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private const val THEME_SESSION_SIZE = 10
private const val MS_PER_DAY = 86_400_000L

/** Formats seconds as m:ss. */
@Composable
fun clockText(seconds: Int): String = stringResource(Res.string.academy_tactics_clock, seconds / 60, seconds % 60)

/** Plays a tactics session: [mode] is `theme:<key>`, `daily` or `cycle`. The facade store keeps rating, solved and cycles. */
@Composable
fun TacticsPlayScreen(facade: TrainingFacade, mode: String, onBack: () -> Unit) {
    var progress by remember(mode) { mutableStateOf(0 to 0) }
    val pool by produceState<List<LessonPosition>?>(null, mode) {
        val onProgress: LoadProgress = { done, total -> progress = done to total }
        value = when {
            mode == "daily" -> listOfNotNull(TacticsPool.shared.daily(currentTimeMillis() / MS_PER_DAY, onProgress))
            mode == "cycle" -> TacticsPool.shared.cycle(onProgress)
            else -> TacticsPool.shared.load(mode.takeIf { it.startsWith("theme:") }?.removePrefix("theme:"), onProgress)
        }
    }
    val loaded = pool
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loaded == null) {
            val (done, total) = progress
            Text(
                if (total > 0) stringResource(Res.string.academy_tactics_play_loading_progress, done, total) else stringResource(Res.string.academy_tactics_play_loading),
                color = ChessTier.colors.support,
            )
            return@Column
        }
        val state = remember(mode) { facade.tacticsStore.load() }
        val positions = remember(loaded, mode) {
            when {
                mode == "daily" || mode == "cycle" -> loaded
                mode.startsWith("theme:") ->
                    TacticsSelector.select(loaded, mode.removePrefix("theme:"), state.rating.rating.roundToInt(), state.solved).take(THEME_SESSION_SIZE)
                else -> emptyList()
            }
        }
        if (positions.isEmpty()) {
            Text(stringResource(Res.string.academy_tactics_play_empty), color = ChessTier.colors.support)
            DsButton(stringResource(Res.string.academy_tactics_back), onBack, Modifier.fillMaxWidth())
            return@Column
        }
        Session(facade, mode, positions, onBack)
    }
}

@Composable
private fun Session(facade: TrainingFacade, mode: String, positions: List<LessonPosition>, onBack: () -> Unit) {
    val saved = remember(mode) { facade.tacticsStore.load() }
    val isTheme = mode.startsWith("theme:")
    RecordResume(
        remember(facade) { app.chesstier.ui.academy.ResumeTarget(facade.tacticsArea, facade.academyStore) }, mode,
        if (isTheme) tacticsThemeText(mode.removePrefix("theme:"), "name") else stringResource(Res.string.academy_resume_tactics_cycle_title),
        stringResource(if (isTheme) Res.string.academy_resume_tactics_theme else Res.string.academy_resume_tactics_cycle),
    )
    val themeNames = TacticsCatalog.themes.associate { it.key to tacticsThemeText(it.key, "name") }
    val tacticsLabel = stringResource(Res.string.mistake_theme_tactics)
    val sourceLabel = if (isTheme) tacticsThemeText(mode.removePrefix("theme:"), "name") else stringResource(Res.string.academy_resume_tactics_cycle_title)
    val run = remember(positions) {
        TacticsRun(positions, saved.rating) { fen, best, themes ->
            facade.reportMistake(MistakeOrigin.TACTICS, fen, best, sourceLabel, themes.firstNotNullOfOrNull { themeNames[it] } ?: tacticsLabel)
        }
    }
    val startedAt = remember(positions) { currentTimeMillis() }
    var tick by remember { mutableStateOf(0) }
    var wrong by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<String?>(null) }
    val doneText = stringResource(Res.string.academy_tactics_play_done)

    fun persist() {
        var state = facade.tacticsStore.load().copy(rating = run.rating)
        val themesById = positions.associate { it.id to it.themes }
        state = run.results.filter { it.second }.fold(state) { acc, (id, _) -> acc.withSolved(id, themesById[id].orEmpty()) }
        facade.tacticsStore.save(state)
    }

    if (mode.startsWith("theme:")) {
        Text(tacticsThemeText(mode.removePrefix("theme:"), "name"), style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 24.sp))
        Text(tacticsThemeText(mode.removePrefix("theme:"), "def"), color = ChessTier.colors.support)
    }
    val current = run.current
    val version = tick
    if (current == null) {
        val clean = run.results.count { it.second }
        val seconds = remember { ((currentTimeMillis() - startedAt) / 1000).toInt() }
        val before = saved.woodpecker
        val after = remember { before.record(CycleRun(before.nextCycle, seconds, clean, positions.size)) }
        LaunchedEffect(Unit) {
            persist()
            if (mode == "cycle" && after != before) facade.tacticsStore.save(facade.tacticsStore.load().copy(woodpecker = after))
        }
        val cycleMessage = if (mode == "cycle") {
            if (after != before) stringResource(Res.string.academy_tactics_cycle_done_ok, before.nextCycle, clockText(seconds), clockText(after.targetSeconds ?: 0))
            else stringResource(Res.string.academy_tactics_cycle_done_retry)
        } else null
        Text(doneText, style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 24.sp))
        Text(stringResource(Res.string.academy_tactics_play_done_clean, clean, positions.size), color = ChessTier.colors.ink)
        Text(stringResource(Res.string.academy_tactics_play_done_rating, run.rating.rating.roundToInt()), color = ChessTier.colors.ink)
        cycleMessage?.let { Text(it, color = ChessTier.colors.accent) }
        DsButton(stringResource(Res.string.academy_tactics_back), onBack, Modifier.fillMaxWidth(), primary = true)
        return
    }
    val game = remember(current.fen(), version) { ChessGame.fromFen(current.fen()) }
    val white = game.fen().split(' ').getOrNull(1) != "b"
    Text(stringResource(Res.string.academy_tactics_play_progress, run.results.size + 1, positions.size), color = ChessTier.colors.support)
    var hint by remember(current) { mutableStateOf<PuzzleHint?>(null) }
    var solvedTo by remember(current) { mutableStateOf<String?>(null) }
    val phase = rememberSolvePhase(current.isSolved, current)
    val interaction = remember(current.fen(), current.isSolved, version) {
        BoardInteraction(
            canPick = { sq -> !current.isSolved && game.pieceAt(sq)?.let { it.isUpperCase() == white } == true },
            targetsFrom = { sq -> game.legalMoves().filter { it.from == sq }.map { it.to }.toSet() },
            onMove = { from, to ->
                val promo = game.promotionChoices(from, to).firstOrNull { it.lowercaseChar() == 'q' }
                val move = app.chesstier.chess.Move.fromUci(from + to + (promo?.lowercaseChar() ?: ""))
                if (move != null) {
                    val attempt = run.attempt(move)
                    wrong = attempt == PuzzleAttempt.Wrong
                    if ((attempt as? PuzzleAttempt.Correct)?.solved == true) solvedTo = to
                    hint = null
                    tick++
                }
            },
        )
    }
    ChessBoardView(
        placement = game.placement,
        userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
        orientation = null,
        highlight = null,
        hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
        interaction = interaction,
        modifier = Modifier.fillMaxWidth(),
        solvedSquare = solvedTo.takeIf { current.isSolved },
    )
    val h = hint
    val message = when {
        current.isSolved && phase == SolvePhase.CELEBRATING -> stringResource(Res.string.solve_bubble)
        current.isSolved -> stringResource(Res.string.academy_tactics_play_right)
        wrong -> stringResource(Res.string.academy_tactics_play_wrong)
        h is PuzzleHint.FromSquare -> stringResource(Res.string.academy_tactics_play_hint_piece, h.square)
        h is PuzzleHint.Theme -> stringResource(Res.string.academy_tactics_play_hint_theme, h.concepts.joinToString { it.name.lowercase().replace('_', ' ') })
        else -> stringResource(Res.string.academy_tactics_play_prompt)
    }
    Text(message, color = ChessTier.colors.ink)
    if (phase == SolvePhase.READY) {
        DsButton(stringResource(Res.string.academy_tactics_play_next), { run.advance(); wrong = false; persist(); tick++ }, Modifier.fillMaxWidth(), primary = true)
    } else if (!current.isSolved) {
        DsButton(stringResource(Res.string.academy_tactics_play_hint), { hint = run.hint(); wrong = false }, Modifier.fillMaxWidth())
        DsButton(stringResource(Res.string.academy_tactics_play_give_up), { run.giveUp(); wrong = false; persist(); tick++ }, Modifier.fillMaxWidth())
    }
}
