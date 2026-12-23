package app.chesstier.ui.academy.tactics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.academy.tactics.PuzzleRush
import app.chesstier.academy.tactics.RushEnd
import app.chesstier.academy.tactics.RushRecord
import app.chesstier.academy.training.BodyText
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.HardCard
import app.chesstier.academy.training.Overline
import app.chesstier.academy.training.TrainingButton
import app.chesstier.celebration.CelebrationKind
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.game.PlayerColor
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.platform.backgroundScope
import app.chesstier.platform.currentTimeMillis
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.resources.Res
import app.chesstier.resources.academy_rush_again
import app.chesstier.resources.academy_rush_back
import app.chesstier.resources.academy_rush_best
import app.chesstier.resources.academy_rush_best_none
import app.chesstier.resources.academy_rush_empty
import app.chesstier.resources.academy_rush_final
import app.chesstier.resources.academy_rush_lives_cd
import app.chesstier.resources.academy_rush_loading
import app.chesstier.resources.academy_rush_new_record
import app.chesstier.resources.academy_rush_over_empty
import app.chesstier.resources.academy_rush_over_lives
import app.chesstier.resources.academy_rush_over_time
import app.chesstier.resources.academy_rush_prompt
import app.chesstier.resources.academy_rush_right
import app.chesstier.resources.academy_rush_rules
import app.chesstier.resources.academy_rush_score
import app.chesstier.resources.academy_rush_solved
import app.chesstier.resources.academy_rush_start
import app.chesstier.resources.academy_rush_time_cd
import app.chesstier.resources.academy_rush_title
import app.chesstier.resources.academy_rush_wrong
import app.chesstier.resources.mistake_theme_tactics
import app.chesstier.ui.BoardColumn
import app.chesstier.ui.BoardColumnScope
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.bad
import app.chesstier.ui.good
import app.chesstier.ui.PromotionFlow
import app.chesstier.ui.PromotionPicker
import app.chesstier.ui.PromotionRequest
import app.chesstier.ui.lessons.ComboBadge
import app.chesstier.ui.lessons.puzzleBoardInteraction
import app.chesstier.ui.rememberCelebration
import kotlin.math.ceil
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

const val RUSH_TIME_TAG = "rush-time"
const val RUSH_LIVES_TAG = "rush-lives"
const val RUSH_SCORE_TAG = "rush-score"
const val RUSH_START_TAG = "rush-start"
const val RUSH_BEST_TAG = "rush-best"
const val RUSH_NEW_RECORD_TAG = "rush-new-record"
const val RUSH_FINAL_TAG = "rush-final"
const val RUSH_FEEDBACK_TAG = "rush-feedback"
const val RUSH_AGAIN_TAG = "rush-again"

/** How the run ended and what it scored (AC-TRE-31, AC-TRE-32). [best] is the record after this run. */
internal data class RushResult(val score: Int, val solved: Int, val end: RushEnd, val best: Int, val newRecord: Boolean)

/** What the last move did, shown for a moment under the board. */
internal sealed interface RushFeedback {
    data class Right(val points: Int) : RushFeedback
    data object Wrong : RushFeedback
}

/** The run and its UI state, outside the composition: rotating or changing font or theme recreates the screen, not the run (AC-TRE-31). */
internal class RushHeld {
    var rush: PuzzleRush? by mutableStateOf(null)
    var result: RushResult? by mutableStateOf(null)
    var feedback: RushFeedback? by mutableStateOf(null)
    var feedbackSeq by mutableStateOf(0)
    var tick by mutableStateOf(0)

    /** A move of the student: asks the run, notes what happened for the line under the board and redraws. */
    fun play(rush: PuzzleRush, move: Move) {
        val before = rush.score
        when (val r = rush.attempt(move)) {
            PuzzleAttempt.Wrong -> { feedback = RushFeedback.Wrong; feedbackSeq++ }
            is PuzzleAttempt.Correct -> if (r.solved) { feedback = RushFeedback.Right(rush.score - before); feedbackSeq++ }
            PuzzleAttempt.Illegal -> Unit
        }
        tick++
    }
}

/** One entry only, keyed by the token the screen saves: a new visit never resumes an old run. */
internal class RushSessions(private val scope: CoroutineScope = backgroundScope(Dispatchers.Default)) {
    class Entry internal constructor(val token: String) {
        internal val poolFlow = MutableStateFlow<List<LessonPosition>?>(null)
        internal val held = RushHeld()
        internal var job: Job? = null
    }

    private var current: Entry? = null

    fun enter(token: String, load: suspend () -> List<LessonPosition>): Entry {
        current?.takeIf { it.token == token }?.let { return it }
        current?.job?.cancel()
        return Entry(token).also { current = it; start(it, load) }
    }

    /** "Jogar de novo": a fresh run over a freshly picked set. */
    fun again(entry: Entry, load: suspend () -> List<LessonPosition>) {
        entry.job?.cancel()
        entry.poolFlow.value = null
        entry.held.rush = null; entry.held.result = null; entry.held.feedback = null; entry.held.tick++
        start(entry, load)
    }

    private fun start(entry: Entry, load: suspend () -> List<LessonPosition>) { entry.job = scope.launch { entry.poolFlow.value = load() } }

    companion object { val shared = RushSessions() }
}

/** Corrida de puzzles (AC-TRE-31): loads the puzzles of the player's band and hands them to [PuzzleRushContent]. */
@Composable
fun PuzzleRushScreen(facade: TrainingFacade, onBack: () -> Unit) = PuzzleRushScreen(facade, onBack, TacticsPool.shared, RushSessions.shared)

@Composable
internal fun PuzzleRushScreen(facade: TrainingFacade, onBack: () -> Unit, pools: TacticsPool, sessions: RushSessions) {
    val token = rememberSaveable { "rush#${Random.nextLong()}" }
    val load: suspend () -> List<LessonPosition> = {
        val state = facade.tacticsStore.load()
        pools.rush(state.ratingFor(facade.tankElo()).rating.roundToInt(), state.solved, Random.nextInt())
    }
    val entry = sessions.enter(token, load)
    val pool = entry.poolFlow.collectAsState().value
    val tactics = stringResource(Res.string.mistake_theme_tactics)
    val source = stringResource(Res.string.academy_rush_title)
    PuzzleRushContent(
        pool, facade.rushRecord, ::currentTimeMillis, entry.held, onBack, onAgain = { sessions.again(entry, load) },
        onMiss = { fen, best, _ -> facade.reportMistake(MistakeOrigin.TACTICS, fen, best, source, tactics) },
    )
}

/** The screen over an already loaded [pool] (null while loading); tests give it a small pool and their own [clock]. */
@Composable
internal fun PuzzleRushContent(
    pool: List<LessonPosition>?, record: RushRecord, clock: () -> Long, held: RushHeld, onBack: () -> Unit, onAgain: () -> Unit,
    onMiss: (fen: String, bestUci: String, themes: Set<String>) -> Unit = { _, _, _ -> },
) {
    val rush = held.rush
    val result = held.result
    when {
        result != null -> RushOver(result, onBack, onAgain)
        rush == null -> RushIntro(record.best, pool, onBack) { pool?.takeIf { it.isNotEmpty() }?.let { held.rush = PuzzleRush(it, clock, onMiss = onMiss); held.tick++ } }
        else -> RushPlaying(rush, held, record)
    }
}

@Composable
private fun RushIntro(best: Int, pool: List<LessonPosition>?, onBack: () -> Unit, onStart: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(Res.string.academy_rush_title), style = ChessTier.type.characterName.copy(fontSize = 40.sp, color = ChessTier.colors.ink))
        HardCard(Modifier.fillMaxWidth()) {
            BodyText(stringResource(Res.string.academy_rush_rules), size = 16)
            Overline(
                if (best > 0) stringResource(Res.string.academy_rush_best, best) else stringResource(Res.string.academy_rush_best_none),
                color = ChessTier.colors.accent, modifier = Modifier.testTag(RUSH_BEST_TAG),
            )
        }
        when {
            pool == null -> BodyText(stringResource(Res.string.academy_rush_loading), color = ChessTier.colors.support)
            pool.isEmpty() -> BodyText(stringResource(Res.string.academy_rush_empty), color = ChessTier.colors.support)
            else -> TrainingButton(stringResource(Res.string.academy_rush_start), onStart, Modifier.fillMaxWidth().testTag(RUSH_START_TAG), primary = true)
        }
        TrainingButton(stringResource(Res.string.academy_rush_back), onBack, Modifier.fillMaxWidth())
    }
}

@Composable
private fun RushPlaying(rush: PuzzleRush, held: RushHeld, record: RushRecord) {
    // The clock is read here, not drawn by a timer of its own: this loop only asks the run to look at it (and redraws the seconds).
    LaunchedEffect(rush) {
        while (rush.poll() == null) { held.tick++; delay(TICK_MS) }
        if (held.result == null) {
            val newRecord = record.submit(rush.score)
            held.result = RushResult(rush.score, rush.solved, checkNotNull(rush.end), record.best, newRecord)
        }
        held.tick++
    }
    LaunchedEffect(held.feedbackSeq) { if (held.feedback != null) { delay(FEEDBACK_MS); held.feedback = null } }
    val version = held.tick
    val current = rush.current
    BoardColumn(Modifier.padding(16.dp)) {
        RushHeader(rush, held)
        if (current == null) return@BoardColumn
        val game = remember(current.fen(), version) { ChessGame.fromFen(current.fen()) }
        val white = current.playerIsWhite
        val promotion = remember(current.fen(), version) { PromotionFlow() }
        fun play(move: Move) = held.play(rush, move)
        val interaction = remember(current.fen(), version) {
            puzzleBoardInteraction(
                game, white, canMove = rush.end == null,
                onPromotion = { from, to, choices -> promotion.begin(PromotionRequest(from, to, choices, white)) },
            ) { uci, _ -> Move.fromUci(uci)?.let(::play) }
        }
        Box(Modifier.board()) {
            ChessBoardView(
                placement = game.placement,
                userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
                orientation = null, highlight = null, hintSquare = null, arrows = emptyList(),
                interaction = interaction,
                modifier = Modifier.fillMaxWidth().testTag(TACTICS_BOARD_TAG),
            )
            promotion.pending?.let { request ->
                PromotionPicker(request, onPick = { piece -> promotion.pick(piece)?.let(::play) }, onCancel = promotion::cancel, modifier = Modifier.matchParentSize())
            }
        }
        val feedback = held.feedback
        val text = when (feedback) {
            is RushFeedback.Right -> stringResource(Res.string.academy_rush_right, feedback.points)
            RushFeedback.Wrong -> stringResource(Res.string.academy_rush_wrong)
            null -> stringResource(Res.string.academy_rush_prompt)
        }
        Text(
            text, Modifier.testTag(RUSH_FEEDBACK_TAG),
            style = ChessTier.type.action.copy(fontSize = 16.sp),
            color = when (feedback) { is RushFeedback.Right -> ChessTier.colors.good; RushFeedback.Wrong -> ChessTier.colors.bad; null -> ChessTier.colors.support },
        )
    }
}

@Composable
private fun BoardColumnScope.RushHeader(rush: PuzzleRush, held: RushHeld) {
    held.tick // read here so the header redraws on its own at every tick: the clock is not snapshot state
    val seconds = ceil(rush.remainingMs / 1000.0).toInt()
    val timeCd = stringResource(Res.string.academy_rush_time_cd, seconds / 60, seconds % 60)
    val livesCd = stringResource(Res.string.academy_rush_lives_cd, rush.livesLeft)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            rushClock(seconds),
            Modifier.testTag(RUSH_TIME_TAG).semantics { contentDescription = timeCd },
            style = ChessTier.type.characterName.copy(fontSize = 34.sp, color = if (seconds <= LOW_TIME_S) ChessTier.colors.bad else ChessTier.colors.ink),
        )
        Row(Modifier.testTag(RUSH_LIVES_TAG).semantics(mergeDescendants = true) { contentDescription = livesCd }) {
            repeat(rush.maxLives) { i ->
                val alive = i < rush.livesLeft
                Text(if (alive) "♥" else "♡", fontSize = 26.sp, color = if (alive) ChessTier.colors.accent else ChessTier.colors.support, modifier = Modifier.alpha(if (alive) 1f else 0.6f))
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(Res.string.academy_rush_score, rush.score), Modifier.testTag(RUSH_SCORE_TAG), style = ChessTier.type.action.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold), color = ChessTier.colors.ink)
            ComboBadge(rush.combo)
        }
    }
}

@Composable
private fun RushOver(result: RushResult, onBack: () -> Unit, onAgain: () -> Unit) {
    // The celebration only exists for a new record (AC-TRE-32); it follows Reduzir movimento, the mute and the foreground by itself.
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (result.newRecord) RecordCelebration() else Text(stringResource(Res.string.academy_rush_title), style = ChessTier.type.characterName.copy(fontSize = 34.sp, color = ChessTier.colors.ink))
        Overline(stringResource(when (result.end) { RushEnd.TIME -> Res.string.academy_rush_over_time; RushEnd.LIVES -> Res.string.academy_rush_over_lives; RushEnd.EMPTY -> Res.string.academy_rush_over_empty }))
        HardCard(Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.academy_rush_final, result.score), Modifier.testTag(RUSH_FINAL_TAG), style = ChessTier.type.characterName.copy(fontSize = 44.sp, color = ChessTier.colors.ink))
            BodyText(stringResource(Res.string.academy_rush_solved, result.solved), size = 16)
            Overline(stringResource(Res.string.academy_rush_best, result.best), color = ChessTier.colors.accent, modifier = Modifier.testTag(RUSH_BEST_TAG))
        }
        TrainingButton(stringResource(Res.string.academy_rush_again), onAgain, Modifier.fillMaxWidth().testTag(RUSH_AGAIN_TAG), primary = true)
        TrainingButton(stringResource(Res.string.academy_rush_back), onBack, Modifier.fillMaxWidth())
    }
}

@Composable
private fun RecordCelebration() {
    val kind = CelebrationKind.TRAINING
    val frame = rememberCelebration(kind, cardCount = 1)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DiamondConfetti(Modifier.padding(top = 4.dp), frame.confetti, kind.intensity)
        Text(
            stringResource(Res.string.academy_rush_new_record),
            Modifier.testTag(RUSH_NEW_RECORD_TAG).graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale },
            style = ChessTier.type.characterName.copy(fontSize = 38.sp, lineHeight = 42.sp, color = ChessTier.colors.accent, fontWeight = FontWeight.SemiBold),
        )
    }
}

/** m:ss, formatted here: the resource formatter does not honour the `%02d` flag (the text came out as "2:%2$02d"). */
internal fun rushClock(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

private const val TICK_MS = 200L
private const val FEEDBACK_MS = 900L
private const val LOW_TIME_S = 15
