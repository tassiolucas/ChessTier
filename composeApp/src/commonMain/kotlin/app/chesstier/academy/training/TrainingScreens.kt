package app.chesstier.academy.training

import app.chesstier.ui.BoardColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import app.chesstier.training.session.CardExit
import app.chesstier.training.session.SettleTiming
import app.chesstier.ui.DropMemo
import app.chesstier.training.session.look
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.chesstier.training.session.PileLayers
import app.chesstier.training.session.UPCOMING_MAX
import app.chesstier.training.session.UpcomingCard
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import app.chesstier.ui.LocalBoardProbe
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.openings.PortugueseNotation
import app.chesstier.resources.*
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.session.CardBack
import app.chesstier.training.session.EloBar
import app.chesstier.training.session.MoveDifference
import app.chesstier.training.session.MoveWhy
import app.chesstier.training.session.PileSlot
import app.chesstier.training.session.RunPhase
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.rememberCelebration
import app.chesstier.celebration.CelebrationKind
import app.chesstier.ui.bad
import app.chesstier.ui.good
import org.jetbrains.compose.resources.stringResource

/** Everything the screen can ask for; the route wires each to the [app.chesstier.training.session.TrainingFlow]. */
class TrainingActions(
    val onBack: () -> Unit,
    val onStart: () -> Unit,
    val onTryAgain: () -> Unit,
    val onSeeMove: () -> Unit,
    val onHint: () -> Unit,
    val onHelp: () -> Unit,
    val onContinue: () -> Unit,
    val onTrainAgain: () -> Unit,
    /** The board finished moving on its own; the next instruction may show. */
    val onSettled: () -> Unit,
    /** The student picked option [it] of the plan question (AC-ACA-22). */
    val onQuiz: (Int) -> Unit = {},
    /** The student picked chapter [it] of the opening (AC-ACA-23). */
    val onPickChapter: (Int) -> Unit = {},
    /** A mistake brought back by a configuration change stays until the student acts: no automatic retry (#609). */
    val holdMistake: Boolean = false,
)

/** What the end screen needs that the session does not know: the pack's names, the Elo gain and the next review. */
data class TrainingContext(
    val title: String, val subtitle: String, val white: Boolean, val levels: String?,
    val eloBefore: Int?, val eloAfter: Int?, val reviewDays: Int?,
    val kind: PackPhase = PackPhase.OPENING, val groupLabel: String? = null,
    /** Right answers in a row, shown as a discreet "xN" (AC-TRE-26). */
    val combo: app.chesstier.stars.Combo = app.chesstier.stars.Combo(),
    /** The chapters of the opening (empty when the line is one chapter or the pack is not an opening), the one in training, and the mastery medal. */
    val chapters: List<ChapterRow> = emptyList(), val chapter: Int = 1, val medal: app.chesstier.training.learn.Medal? = null,
    /** Stars earned in this run, for the end screen of a chapter. */
    val chapterStars: Int = 0,
    /** Stars and medal of the training just finished, for a training without chapters (AC-ACA-26); null where nothing records them. */
    val reward: app.chesstier.academy.mastery.MasteryUpdate? = null,
)

@Composable
private fun san(s: String) = PortugueseNotation.fromSan(s)

@Composable
private fun Screen(header: String, a: TrainingActions, content: @Composable () -> Unit) {
    // The content stays in ONE column with its own spacing, as before: BoardColumn spaces every direct child, and a state with more
    // children than another moved the board (#519).
    BoardColumn(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), spacing = 0.dp) {
        TrainingHeader(header, a.onBack, stringResource(Res.string.nav_back))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
    }
}

@Composable
fun TrainingScreen(view: TrainingView, ctx: TrainingContext, interaction: BoardInteraction?, a: TrainingActions) {
    val header = stringResource(Res.string.academy_training_header_title, ctx.title)
    // The screen the board is moving away from: Settling keeps its room (#519), so the board never changes place.
    val held = remember { HeldScreen() }
    if (view is TrainingView.Run || view is TrainingView.Hardest) held.view = view
    val drop = remember { DropMemo() }
    CompositionLocalProvider(LocalTrainingDrop provides drop) { TrainingViews(view, ctx, interaction, a, header, held) }
}

@Composable
private fun TrainingViews(view: TrainingView, ctx: TrainingContext, interaction: BoardInteraction?, a: TrainingActions, header: String, held: HeldScreen) {
    when (view) {
        is TrainingView.Intro -> IntroScreen(view, ctx, a)
        is TrainingView.Run -> Screen(header, a) { RunScreen(view, ctx.kind, ctx.white, ctx.combo, interaction, a) }
        is TrainingView.Hardest -> Screen(header, a) { HardestScreen(view, ctx.kind, ctx.white, interaction, a) }
        is TrainingView.Card -> Screen(header, a) { CardScreen(view, ctx.white, interaction, a) }
        is TrainingView.Settling -> Screen(header, a) { SettlingScreen(view, ctx.white, held.view, a) }
        is TrainingView.Done -> DoneScreen(view, ctx, a)
    }
}

/** The last run/hardest view shown, so a settling board can keep the header and the strip of the screen it came from. */
private class HeldScreen { var view: TrainingView? = null }

/** Takes its room but is not drawn nor read: what the screen shows around the board while the board moves (#519). */
private fun Modifier.held(): Modifier = graphicsLayer { alpha = 0f }.clearAndSetSemantics {}

/** The header of a run/hardest screen, invisible: same rows, same heights, so the board stays where it was. */
@Composable
private fun HeldHeader(from: TrainingView?) {
    val hardest = from is TrainingView.Hardest
    val total = when (from) { is TrainingView.Run -> from.total; is TrainingView.Hardest -> from.total; else -> 1 }
    ProgressDots(0, total.coerceAtLeast(1), Modifier.held())
    Row(Modifier.fillMaxWidth().held(), horizontalArrangement = Arrangement.SpaceBetween) {
        Overline(stringResource(Res.string.academy_training_phase_guided))
        Overline(stringResource(Res.string.academy_training_phase_alone))
    }
    if (hardest) Box(Modifier.padding(horizontal = 14.dp, vertical = 7.dp).held()) { Text(" ", style = ChessTier.type.plate.copy(fontSize = 12.sp)) }
}

/**
 * The board moves first (#486): each frame slides in and stays, the closing frame is held longer, and only then does the
 * instruction come. A phase that ends says "Fase concluída" and fades to the next start position instead of cutting.
 */
@Composable
private fun SettlingScreen(v: TrainingView.Settling, white: Boolean, from: TrainingView?, a: TrainingActions) {
    val reduce = LocalReduceMotion.current
    val settle = remember(v.settle, reduce) { v.settle.forMotion(reduce) }
    var shown by remember(settle) { mutableStateOf(0) }
    var fading by remember(settle) { mutableStateOf(false) }
    val exitProgress = remember(settle) { Animatable(0f) }
    LaunchedEffect(settle) {
        settle.frames.forEachIndexed { i, f -> shown = i; delay(f.holdMs) }
        if (settle.exit != null) exitProgress.animateTo(1f, tween(if (reduce) FADE_MS else EXIT_MS)) // the card leaves the table (#489)
        else if (v.fadesToNext && !reduce) { fading = true; delay(FADE_MS.toLong()) }
        a.onSettled()
    }
    val frame = settle.frames[shown]
    val exit = settle.exit
    if (exit != null) {
        CardLeaving(v, frame.fen, frame.moved, white, exit, exitProgress.value, settle.from)
        return
    }
    HeldHeader(from)
    Crossfade(fading, animationSpec = tween(FADE_MS)) { toNext ->
        TrainingBoard(if (toNext) v.next else frame.fen, white, emptyList(), null, lastMove = frame.moved.takeIf { !toNext }, enterFrom = settle.from.takeIf { !toNext })
    }
    if (settle.completed && shown == settle.frames.lastIndex) InstructionStrip(stringResource(Res.string.academy_training_phase_done))
    else InstructionStrip(stringResource(Res.string.academy_training_your_turn), Modifier.held())
}

private const val FADE_MS = 350
private const val EXIT_MS = 450
private const val FLIP_MS = 400
private const val ENTER_MS = 300

@Composable
private fun IntroScreen(v: TrainingView.Intro, ctx: TrainingContext, a: TrainingActions) =
    Screen(stringResource(ctx.kind.header()), a) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(introOverline(ctx))
            Text(ctx.title, style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 34.sp, lineHeight = 38.sp))
            BodyText(ctx.subtitle, size = 14, color = ChessTier.colors.support)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TrainingBoard(v.fen, ctx.white, emptyList(), null, Modifier.width(INTRO_BOARD))
        }
        // A variant without a text of its own has no "why" (the pack's belongs to the main line); its concepts still show.
        if (v.why != null || v.tags.isNotEmpty()) HardCard(Modifier.fillMaxWidth()) {
            v.why?.let { Overline(stringResource(ctx.kind.whyLabel())); BodyText(it, size = 16) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { v.tags.forEach { ConceptChip(it.cap()) } }
        }
        if (ctx.chapters.isNotEmpty()) ChaptersCard(ctx.chapters, ctx.chapter, ctx.medal, a.onPickChapter)
        StepsRow()
        TrainingButton(stringResource(ctx.kind.startLabel()), a.onStart, Modifier.fillMaxWidth(), primary = true)
        BodyText(stringResource(ctx.kind.footer(), v.moves, v.minutes), size = 12, align = TextAlign.Center, color = ChessTier.colors.support, modifier = Modifier.fillMaxWidth())
    }

private val INTRO_BOARD = 256.dp

@Composable
private fun introOverline(ctx: TrainingContext): String = unbreakableRanges(introOverlineRaw(ctx))

/** A level range ("N1–N3", "400–800") must not break at its dash (#570): word joiners glue both sides. */
private fun unbreakableRanges(text: String): String = text.replace("–", "\u2060–\u2060")

@Composable
private fun introOverlineRaw(ctx: TrainingContext): String = when (ctx.kind) {
    PackPhase.OPENING -> {
        val side = stringResource(if (ctx.white) Res.string.academy_training_side_white else Res.string.academy_training_side_black)
        stringResource(Res.string.academy_training_intro_overline, side, ctx.levels.orEmpty()).removeSuffix(" · ")
    }
    PackPhase.MIDDLEGAME -> stringResource(Res.string.academy_training_overline_middlegame, ctx.levels.orEmpty()).removeSuffix(" · ")
    PackPhase.ENDGAME -> stringResource(Res.string.academy_training_overline_endgame, ctx.groupLabel.orEmpty(), ctx.levels.orEmpty()).trim().removeSuffix("·").trim()
}

private fun PackPhase.header() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_header_openings
    PackPhase.MIDDLEGAME -> Res.string.academy_training_header_middlegame
    PackPhase.ENDGAME -> Res.string.academy_training_header_endgames
}
private fun PackPhase.whyLabel() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_why_line
    PackPhase.MIDDLEGAME -> Res.string.academy_training_why_theme
    PackPhase.ENDGAME -> Res.string.academy_training_why_ending
}
private fun PackPhase.startLabel() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_start
    PackPhase.MIDDLEGAME -> Res.string.academy_training_start_middlegame
    PackPhase.ENDGAME -> Res.string.academy_training_start_endgame
}
private fun PackPhase.footer() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_intro_footer
    PackPhase.MIDDLEGAME -> Res.string.academy_training_intro_footer_middlegame
    PackPhase.ENDGAME -> Res.string.academy_training_intro_footer_endgame
}
private fun PackPhase.stepCounter() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_move_counter
    PackPhase.MIDDLEGAME -> Res.string.academy_training_position_counter
    PackPhase.ENDGAME -> Res.string.academy_training_step_counter
}
private fun PackPhase.whyMove() = when (this) {
    PackPhase.MIDDLEGAME -> Res.string.academy_training_key_move
    else -> Res.string.academy_training_why_move
}
private fun PackPhase.doneOverline() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_done_overline
    PackPhase.MIDDLEGAME -> Res.string.academy_training_done_overline_middlegame
    PackPhase.ENDGAME -> Res.string.academy_training_done_overline_endgame
}
private fun PackPhase.doneSub() = when (this) {
    PackPhase.OPENING -> Res.string.academy_training_done_sub
    PackPhase.MIDDLEGAME -> Res.string.academy_training_done_sub_middlegame
    PackPhase.ENDGAME -> Res.string.academy_training_done_sub_endgame
}

@Composable
private fun StepsRow() {
    val steps = listOf(Res.string.academy_training_step_guided, Res.string.academy_training_step_alone, Res.string.academy_training_step_hardest, Res.string.academy_training_step_pile)
    CellStrip(steps.mapIndexed { i, label -> StripCell((i + 1).toString(), stringResource(label)) })
}

@Composable
internal fun Counters(counts: Map<PileSlot, Int>) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    PileCounter(counts[PileSlot.IN_PILE] ?: 0, stringResource(Res.string.academy_training_pile_in), ChessTier.colors.ink, Modifier.weight(1f))
    PileCounter(counts[PileSlot.COMING_BACK] ?: 0, stringResource(Res.string.academy_training_pile_soon), ChessTier.colors.bad, Modifier.weight(1f))
    PileCounter(counts[PileSlot.IN_HEAD] ?: 0, stringResource(Res.string.academy_training_pile_head), ChessTier.colors.good, Modifier.weight(1f))
}

@Composable
private fun RunScreen(v: TrainingView.Run, kind: PackPhase, white: Boolean, combo: app.chesstier.stars.Combo, interaction: BoardInteraction?, a: TrainingActions) {
    ProgressDots(v.step - 1, v.total)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Overline(stringResource(kind.stepCounter(), v.step, v.total))
        app.chesstier.ui.lessons.ComboBadge(combo)
        Overline(stringResource(if (v.phase == RunPhase.GUIDED) Res.string.academy_training_phase_guided else Res.string.academy_training_phase_alone))
    }
    TrainingBoard(v.played ?: v.fen, white, v.arrows, interaction.takeIf { v.mistake == null })
    when {
        v.mistake != null -> Mistake(v.mistake!!, a)
        v.why != null -> WhyCard(v.why!!, kind, withTitle = true)
        else -> {
            // Play before reading (AC-ACA-21): what the last move taught shows under the board, the next instruction right below.
            v.learned?.let { LearnedCard(it, white, a.onQuiz) }
            InstructionStrip(stringResource(if (v.phase == RunPhase.GUIDED) Res.string.academy_training_follow_arrow else Res.string.academy_training_your_turn))
        }
    }
}

@Composable
private fun WhyCard(why: MoveWhy, kind: PackPhase, withTitle: Boolean) = HardCard(Modifier.fillMaxWidth()) {
    // The why in one line; plan, reply and concepts stay behind "ver mais" (AC-ACA-21).
    var expanded by rememberSaveable(why.san) { mutableStateOf(false) }
    val line = app.chesstier.training.learn.WhyLine.of(why.why)
    if (withTitle) Overline(stringResource(kind.whyMove(), san(why.san)))
    BodyText(if (expanded) why.why else line.text)
    if (expanded) {
        why.plan?.let { Divider(); Overline(stringResource(Res.string.academy_training_plan)); BodyText(it, size = 15) }
        why.reply?.let { Overline(stringResource(Res.string.academy_training_reply)); BodyText(it, size = 15) }
        if (why.tags.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { why.tags.take(2).forEach { ConceptChip(it.cap()) } }
    }
    if (line.truncated || !why.plan.isNullOrBlank() || !why.reply.isNullOrBlank() || why.tags.isNotEmpty()) SeeMore(expanded) { expanded = !expanded }
}

@Composable
private fun Mistake(d: MoveDifference, a: TrainingActions) {
    // Time to read the explanation, then the position goes back by itself; the button is for whoever wants to go sooner (#589).
    if (!a.holdMistake) LaunchedEffect(d) { delay(SettleTiming.AUTO_RETRY_MS); a.onTryAgain() }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ConceptChip(stringResource(Res.string.academy_training_you_played, san(d.playedSan)), color = ChessTier.colors.bad)
        ConceptChip(stringResource(Res.string.academy_training_line_asks, san(d.expectedSan)), color = ChessTier.colors.good)
    }
    HardCard(Modifier.fillMaxWidth()) {
        Overline(stringResource(Res.string.academy_training_difference))
        BodyText(d.lineWhy)
        d.plan?.let { Overline(stringResource(Res.string.academy_training_plan)); BodyText(it, size = 15) }
    }
    ButtonRow {
        TrainingButton(stringResource(Res.string.academy_training_try_again), a.onTryAgain, Modifier.weight(1f), primary = true)
        TrainingButton(stringResource(Res.string.academy_training_see_move), a.onSeeMove, Modifier.weight(1f))
    }
}

@Composable
private fun HardestScreen(v: TrainingView.Hardest, kind: PackPhase, white: Boolean, interaction: BoardInteraction?, a: TrainingActions) {
    ProgressDots(v.position - 1, v.total)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Overline(stringResource(Res.string.academy_training_hard_counter, v.position, v.total))
        Overline(stringResource(Res.string.academy_training_phase_hardest))
    }
    Box(Modifier.background(ChessTier.colors.accent).padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(stringResource(Res.string.academy_training_hard_tag).uppercase(), style = ChessTier.type.plate.copy(color = ChessTier.colors.bubble, fontSize = 12.sp))
    }
    TrainingBoard(v.played ?: v.fen, white, v.arrows, interaction.takeIf { v.mistake == null })
    when {
        v.mistake != null -> Mistake(v.mistake!!, a)
        v.why != null -> WhyCard(v.why!!, kind, withTitle = true)
        else -> {
            HardCard(Modifier.fillMaxWidth()) {
                Overline(stringResource(Res.string.academy_training_remember))
                BodyText(stringResource(Res.string.academy_training_remember_body))
                v.hint?.let { ConceptChip(stringResource(Res.string.academy_training_hint_chip, it.cap())) }
            }
            ButtonRow {
                TrainingButton(stringResource(Res.string.academy_training_see_hint), a.onHint, Modifier.weight(1f))
                TrainingButton(stringResource(Res.string.academy_training_ask_help), a.onHelp, Modifier.weight(1f))
            }
            BodyText(stringResource(Res.string.academy_training_play_on_board), size = 12, align = TextAlign.Center, color = ChessTier.colors.support, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CardScreen(v: TrainingView.Card, white: Boolean, interaction: BoardInteraction?, a: TrainingActions) {
    Counters(v.counts)
    CardEntering {
        FlipCard(
            back = v.back, behind = animatedLayers(layersBehind(v.behind)),
            front = { CardFront(v, white, interaction.takeIf { v.back == null }) },
            backFace = { CardBackFace(it, white, interaction) },
        )
    }
    if (v.back == null) {
        TrainingButton(stringResource(Res.string.academy_training_ask_help), a.onHelp, Modifier.fillMaxWidth())
        BodyText(stringResource(Res.string.academy_training_card_help_note), size = 14, italic = true, align = TextAlign.Center, color = ChessTier.colors.support, modifier = Modifier.fillMaxWidth())
    } else {
        InstructionStrip(stringResource(Res.string.academy_training_play_the_move))
        BodyText(stringResource(Res.string.academy_training_card_back_note), size = 14, italic = true, align = TextAlign.Center, color = ChessTier.colors.support, modifier = Modifier.fillMaxWidth())
    }
}

/** The next card slides in from the pile instead of appearing (no motion when reduced). */
@Composable
private fun CardEntering(content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(ENTER_MS)) }
    val lift = with(LocalDensity.current) { ENTER_LIFT.toPx() }
    Box(Modifier.graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * lift }) { content() }
}

private val ENTER_LIFT = 28.dp

/**
 * The card turns over (#489): the front is the position and the question, the back the move and why. The answer is "behind"
 * the card, so the front never shows it. A vertical-axis flip of [FLIP_MS]; with reduced motion the faces cross-fade.
 */
@Composable
private fun FlipCard(back: CardBack?, behind: Float, front: @Composable ColumnScope.() -> Unit, backFace: @Composable ColumnScope.(CardBack) -> Unit) {
    val reduce = LocalReduceMotion.current
    if (reduce) {
        Crossfade(back, animationSpec = tween(FADE_MS)) { b ->
            HardCard(Modifier.fillMaxWidth(), layers = behind) { if (b == null) front() else backFace(b) }
        }
        return
    }
    val turn by animateFloatAsState(if (back != null) 180f else 0f, tween(FLIP_MS), label = "flip")
    val showBack = back != null && turn > 90f
    val camera = with(LocalDensity.current) { 16.dp.toPx() * 8 }
    HardCard(Modifier.fillMaxWidth().graphicsLayer { rotationY = if (turn > 90f) turn - 180f else turn; cameraDistance = camera }, layers = behind) {
        if (showBack && back != null) backFace(back) else front()
    }
}

@Composable
private fun ColumnScope.CardFront(v: TrainingView.Card, white: Boolean, interaction: BoardInteraction?) {
    Overline(stringResource(Res.string.academy_training_card_label, v.moveNumber))
    CardQuestion()
    TrainingBoard(v.fen, white, emptyList(), interaction)
    CardSideLine(v.white)
}

@Composable
private fun CardQuestion(modifier: Modifier = Modifier) =
    Text(stringResource(Res.string.academy_training_card_question), modifier, style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))

@Composable
private fun CardSideLine(white: Boolean, modifier: Modifier = Modifier) =
    Overline(stringResource(if (white) Res.string.academy_training_white_plays else Res.string.academy_training_black_plays), color = ChessTier.colors.ink, align = TextAlign.Center, modifier = modifier.fillMaxWidth())

/** The back of a missed or revealed card: the line's move (arrow) and why; the board stays live: the student plays the move to go on (#489). */
@Composable
private fun ColumnScope.CardBackFace(b: CardBack, white: Boolean, interaction: BoardInteraction?) {
    Text(stringResource(Res.string.academy_training_why_title), style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
    Overline(stringResource(Res.string.academy_training_card_move, b.moveNumber, stringResource(if (b.white) Res.string.academy_training_side_white else Res.string.academy_training_side_black)))
    TrainingBoard(
        b.fen, white,
        listOf(app.chesstier.training.session.TrainingArrow(b.arrow.first, b.arrow.second, app.chesstier.training.session.TrainingArrowKind.RIGHT)),
        interaction,
    )
    Text(san(b.why.san), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 38.sp, lineHeight = 42.sp))
    Divider()
    Overline(stringResource(Res.string.academy_training_why_label))
    BodyText(b.why.why, size = 16)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        b.why.plan?.let { Column(Modifier.weight(1f)) { Overline(stringResource(Res.string.academy_training_plan)); BodyText(it, size = 15) } }
        b.why.reply?.let { Column(Modifier.weight(1f)) { Overline(stringResource(Res.string.academy_training_reply)); BodyText(it, size = 15) } }
    }
}

/**
 * A card that was just answered, at [progress] 0..1 of leaving the table (#489): the move is on the board with the green
 * frame and a ✓; then a solved card flies out (to "Na cabeça") and a missed one slides down to the bottom of the pile.
 */
@Composable
internal fun CardLeaving(v: TrainingView.Settling, fen: String, moved: Pair<String, String>?, white: Boolean, exit: CardExit, progress: Float, enterFrom: String? = null) {
    Counters(v.counts)
    val look = exit.look
    val behind = animatedLayers(layersBehind(if (exit == CardExit.SOLVED) v.queued else v.queued - 1))
    val density = LocalDensity.current
    val lift = with(density) { EXIT_LIFT.toPx() }
    val step = with(density) { STACK_STEP.toPx() }
    val c = ChessTier.colors
    val reduce = LocalReduceMotion.current
    val face: @Composable ColumnScope.() -> Unit = {
        Overline(stringResource(Res.string.academy_training_card_label, moveNumberOf(fen)))
        CardQuestion(Modifier.held()) // the front's question keeps its row: the board does not rise while the card leaves (#519)
        Box {
            TrainingBoard(fen, white, emptyList(), null, lastMove = moved, frame = if (look.greenFrame) c.good else c.ink, enterFrom = enterFrom)
            if (look.check) Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(CHECK_SIZE).background(c.good, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("✓", style = ChessTier.type.action.copy(color = c.bubble, fontSize = 22.sp)) }
        }
        CardSideLine(white, Modifier.held())
    }
    val reach = STACK_STEP * behind
    if (!look.behindStack) {
        // The next card is already under it with its own position: it rises to the top as this one flies out (#520).
        Box(Modifier.fillMaxWidth()) {
            PileUnderlay(v.upcoming, behind, white, promote = if (reduce) 1f else progress, Modifier.matchParentSize().padding(end = reach, bottom = reach))
            HardCard(
                Modifier.fillMaxWidth().padding(end = reach, bottom = reach).graphicsLayer {
                    if (!reduce) { translationX = size.width * 1.15f * progress; translationY = -lift * progress; rotationZ = 14f * progress }
                    alpha = 1f - progress * progress
                },
                shadow = 0.dp, content = face,
            )
        }
        return
    }
    // A missed card: it comes off the top, slides down, then passes behind the pile and lands at the bottom of it.
    Box(Modifier.fillMaxWidth()) {
        // the pile: the next card with its position and layers, drawn above the leaving card once that goes behind (zIndex flips at half)
        PileUnderlay(v.upcoming, behind + 1f, white, promote = 1f, Modifier.matchParentSize().zIndex(0.5f).padding(end = reach, bottom = reach))
        val out = (progress / 0.5f).coerceIn(0f, 1f)        // 0..1: slides down off the pile
        val back = ((progress - 0.5f) / 0.5f).coerceIn(0f, 1f) // 0..1: tucks in under it
        HardCard(
            Modifier.fillMaxWidth().zIndex(if (progress < 0.5f) 1f else 0f).padding(end = reach, bottom = reach).graphicsLayer {
                if (reduce) { alpha = 1f - progress; return@graphicsLayer }
                val s = 1f - 0.04f * progress
                scaleX = s; scaleY = s
                translationY = size.height * 0.32f * out - (size.height * 0.32f - step * (behind + 1)) * back
                translationX = step * (behind + 1) * back
            },
            shadow = 0.dp, content = face,
        )
    }
}

private fun moveNumberOf(fen: String) = fen.split(' ').getOrNull(5)?.toIntOrNull() ?: 1

/**
 * The pile under the card on the table (#520): the next cards come with their real positions, loaded ahead and a little
 * darker (the farther down, the darker); [promote] 0..1 lifts them one place up. At most [UPCOMING_MAX] boards are drawn,
 * the other layers are plain sheets. Same size as the card on top (it fills its parent).
 */
@Composable
private fun PileUnderlay(upcoming: List<UpcomingCard>, layers: Float, white: Boolean, promote: Float, modifier: Modifier) {
    val c = ChessTier.colors
    val step = with(LocalDensity.current) { STACK_STEP.toPx() }
    Box(modifier) {
        Box(Modifier.matchParentSize().drawBehind { translate(-step * promote, -step * promote) { drawStack(layers, c.bubble, c.ink) } })
        upcoming.take(minOf(ceil(layers).toInt(), UPCOMING_MAX)).withIndex().reversed().forEach { (i, card) ->
            val depth = i + 1 - promote // 0 = on top
            Box(
                Modifier.matchParentSize().offset { IntOffset((step * depth).roundToInt(), (step * depth).roundToInt()) }
                    .background(c.bubble).border(BORDER, c.ink).padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Overline(stringResource(Res.string.academy_training_card_label, moveNumberOf(card.fen)))
                    // Decoration under the front card: not the board being played, so the #519 probe skips it.
                    CompositionLocalProvider(LocalBoardProbe provides null) { TrainingBoard(card.fen, white, emptyList(), null, portal = false) }
                }
                Box(Modifier.matchParentSize().background(c.ink.copy(alpha = (SCRIM * depth).coerceIn(0f, SCRIM * UPCOMING_MAX))))
            }
        }
    }
}

private const val SCRIM = 0.08f

/** Layers drawn behind the card on the table for [cards] waiting: the table card is one of [PileLayers.MAX]. */
internal fun layersBehind(cards: Int) = (PileLayers.of(cards + 1) - 1).coerceAtLeast(0)

private val EXIT_LIFT = 60.dp
private val CHECK_SIZE = 36.dp

@Composable
private fun DoneScreen(v: TrainingView.Done, ctx: TrainingContext, a: TrainingActions) {
    val kind = CelebrationKind.TRAINING
    val frame = rememberCelebration(kind, cardCount = 3)
    fun Modifier.entering(card: Int) = graphicsLayer { alpha = frame.cards[card]; translationY = (1f - frame.cards[card]) * 24.dp.toPx() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DiamondConfetti(Modifier.padding(top = 12.dp), frame.confetti, kind.intensity)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(stringResource(ctx.kind.doneOverline(), ctx.title), color = ChessTier.colors.support)
            Text(stringResource(Res.string.academy_training_done_title), modifier = Modifier.graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale }, style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 42.sp, lineHeight = 46.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
            BodyText(stringResource(ctx.kind.doneSub(), v.moves), size = 15, color = ChessTier.colors.support)
        }
        if (ctx.chapters.isNotEmpty()) HardCard(Modifier.fillMaxWidth().entering(0), shadow = 4.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Overline(stringResource(Res.string.academy_learn_done_chapter, ctx.chapter))
                StarSquares(ctx.chapterStars)
            }
        }
        ctx.reward?.let { RewardCard(it, Modifier.entering(0)) }
        HardCard(Modifier.fillMaxWidth().entering(0), shadow = 4.dp) {
            BodyText(stringResource(if (v.errors == 0) Res.string.academy_training_done_note else Res.string.academy_training_done_note_errors), size = 16)
        }
        val before = ctx.eloBefore
        val after = ctx.eloAfter
        if (before != null && after != null && after > before) {
            val bar = EloBar.of(before, after)
            HardCard(Modifier.fillMaxWidth().entering(1)) {
                Overline(stringResource(Res.string.academy_training_elo_gained))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("+${frame.eloShown(before, after) - before}", style = ChessTier.type.characterName.copy(color = ChessTier.colors.good, fontSize = 52.sp, lineHeight = 56.sp))
                    Text(stringResource(Res.string.academy_training_elo_range, before, after), style = ChessTier.type.action.copy(color = ChessTier.colors.ink, fontSize = 15.sp))
                }
                EloProgressBar(bar.before, bar.gain * frame.bar)
            }
        }
        HardCard(Modifier.fillMaxWidth().entering(2), shadow = 4.dp) {
            Overline(stringResource(Res.string.academy_training_next_review))
            val days = ctx.reviewDays ?: 1
            Text(
                if (days <= 1) stringResource(Res.string.academy_training_next_tomorrow, v.cards) else stringResource(Res.string.academy_training_next_days, days, v.cards),
                style = ChessTier.type.action.copy(color = ChessTier.colors.ink, fontSize = 18.sp),
            )
            BodyText(stringResource(Res.string.academy_training_next_note), size = 14, color = ChessTier.colors.support)
        }
        Box(Modifier.padding(top = 24.dp))
        TrainingButton(stringResource(Res.string.training_continue), a.onContinue, Modifier.fillMaxWidth(), primary = true)
        TrainingButton(stringResource(Res.string.academy_training_again), a.onTrainAgain, Modifier.fillMaxWidth())
    }
}

private fun String.cap() = replaceFirstChar { it.uppercase() }

/**
 * The medal of a training without chapters (AC-ACA-26), laid out as the chapter card above it: the plate and the stars in a row,
 * what the stars were given for and the one line that says what is left for the next medal.
 */
@Composable
private fun RewardCard(reward: app.chesstier.academy.mastery.MasteryUpdate, modifier: Modifier = Modifier) =
    HardCard(modifier.fillMaxWidth().testTag(TRAINING_REWARD_TAG), shadow = 4.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            MedalChip(reward.after.mastery)
            StarSquares(reward.stars)
        }
        if (reward.leveledUp) Overline(stringResource(Res.string.academy_mastery_up))
        BodyText(stringResource(starsReasonText(reward.stars)), size = 16)
        BodyText(stringResource(masteryGoalText(reward.after.goal)), size = 15, color = ChessTier.colors.support)
    }

const val TRAINING_REWARD_TAG = "training-reward"
