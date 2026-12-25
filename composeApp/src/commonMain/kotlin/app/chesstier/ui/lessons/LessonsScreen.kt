package app.chesstier.ui.lessons

import app.chesstier.lessons.challengeCardTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.resources.*
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonLevel
import app.chesstier.lessons.LessonState
import app.chesstier.stars.StarBook
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.Lesson
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTier
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

enum class LessonRowState { Done, Current, Locked }

enum class LessonRowKind { Puzzle, Game }

private val NUMBER_FRAME = 44.dp

private fun LessonState.toRow() = when (this) {
    LessonState.DONE -> LessonRowState.Done
    LessonState.CURRENT -> LessonRowState.Current
    LessonState.LOCKED -> LessonRowState.Locked
}

private fun LessonFormat.toRow() = if (this is LessonFormat.Puzzles) LessonRowKind.Puzzle else LessonRowKind.Game

private fun LessonLevel.dots(): String = "●".repeat(ordinal + 1) + "○".repeat(LessonLevel.entries.size - ordinal - 1)

/** Design-system card (bubble fill, ink border, flat shadow); locked = flat grey disabled card, solid border, no shadow. */
@Composable
private fun cardSurface(unlocked: Boolean): Modifier {
    val colors = ChessTier.colors
    return if (unlocked) {
        Modifier.flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.ink)
    } else {
        Modifier.background(colors.support.copy(alpha = 0.14f)).hairline(colors.line)
    }
}

/** One stop of the trail ("Linha da trilha" of the design). Current and done rows react to taps (done = replay); locked ones do not. */
@Composable
fun LessonRow(
    number: Int,
    title: String,
    subtitle: String,
    level: LessonLevel,
    state: LessonRowState,
    kind: LessonRowKind,
    playLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kindLabel: String = "",
    /** Replaces the number in the frame (the tutorial card has none). */
    mark: String? = null,
    showLevel: Boolean = true,
    highlightLabel: String? = null,
    /** Best stars of this lesson (AC-AUL-45); shown on done lessons only, 0 = none yet, null = this row has none (Primeiros passos). */
    stars: Int? = null,
) {
    val colors = ChessTier.colors
    val locked = state == LessonRowState.Locked
    val tap = if (state != LessonRowState.Locked) Modifier.clickable(onClick = onClick) else Modifier
    val surface = if (highlightLabel != null) Modifier.flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.accent, 3.dp) else cardSurface(unlocked = !locked)
    val ink = if (locked) colors.support else colors.ink
    // The current card (the one with "Jogar") puts its labels on a full-width line above the row: beside the button the column is too narrow and
    // "QUEBRA-CABEÇA" broke in the middle at font 1,3 (AC-LAY-01).
    val labelsOnTop = state == LessonRowState.Current || highlightLabel != null
    Column(modifier.fillMaxWidth().then(surface).then(tap).padding(12.dp)) {
    if (labelsOnTop) {
        if (highlightLabel != null) Text(highlightLabel, style = ChessTier.type.plate.copy(fontSize = 12.sp, lineHeight = (12 * LINE_LABEL).sp, fontWeight = FontWeight.Bold), color = colors.accent)
        if (kindLabel.isNotEmpty()) Text(kindLabel, Modifier.padding(bottom = LABEL_GAP), style = ChessTier.type.plate.copy(fontSize = 11.sp, lineHeight = (11 * LINE_LABEL).sp), color = colors.support)
    }
    // AC-AUL-52: number, text and the column on the right (button, stars, level) share a line while the longest word of the text fits
    // beside them; when it does not (small phone, font 1,3) the right column drops under the text, so the card grows and nothing is cut.
    SideOrStacked(gap = 12.dp) {
        // The number sits with the icon: puzzle stops show a square frame, game stops a filled one.
        val frame = if (kind == LessonRowKind.Puzzle) Modifier.hairline(ink) else Modifier.background(ink)
        Box(Modifier.size(NUMBER_FRAME).then(frame), contentAlignment = Alignment.Center) {
            val text = if (state == LessonRowState.Done) stringResource(Res.string.lesson_done_mark) else mark ?: number.toString()
            val numberColor = if (kind == LessonRowKind.Puzzle) ink else colors.background
            Text(text, style = ChessTier.type.plate.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = numberColor)
        }
        Column {
            if (!labelsOnTop && kindLabel.isNotEmpty()) Text(kindLabel, Modifier.padding(bottom = LABEL_GAP), style = ChessTier.type.plate.copy(fontSize = 11.sp, lineHeight = (11 * LINE_LABEL).sp), color = colors.support)
            Text(title, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = (16 * LINE_SPEECH).sp, fontWeight = FontWeight.SemiBold), color = ink)
            if (subtitle.isNotBlank()) Text(subtitle, style = ChessTier.type.speech.copy(fontSize = 12.sp, lineHeight = (12 * LINE_SPEECH).sp), color = colors.support)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (state == LessonRowState.Current) {
                ChessButton(playLabel, ButtonKind.Primary, onClick)
            }
            if (state == LessonRowState.Done && stars != null) StarsRow(stars, size = 16.sp)
            if (showLevel) Text(level.dots(), style = ChessTier.type.plate.copy(fontSize = 12.sp), color = ink)
        }
    }
    }
}

/** Line spacing of the Penpot design system: 1,3 for Newsreader (text) and 1,25 for Archivo Narrow (labels). */
private const val LINE_SPEECH = 1.3f
private const val LINE_LABEL = 1.25f

/** Space between the kind label and the title (4 dp, a step the app already uses). */
private val LABEL_GAP = 4.dp

/**
 * Three children: number, text, right column. Side by side (centered, the text takes what is left) when the longest word of the
 * text fits; otherwise the number and text share the first line and the right column goes below, to the end.
 */
@Composable
private fun SideOrStacked(gap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val (numberM, textM, endM) = measurables
        val g = gap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val number = numberM.measure(loose)
        val end = endM.measure(loose)
        val textMin = textM.minIntrinsicWidth(Int.MAX_VALUE)
        val side = number.width + g + textMin + g + end.width <= constraints.maxWidth
        val width = constraints.maxWidth
        if (side) {
            val text = textM.measure(loose.copy(maxWidth = (width - number.width - end.width - 2 * g).coerceAtLeast(0)))
            val h = maxOf(number.height, text.height, end.height)
            layout(width, h) {
                number.placeRelative(0, (h - number.height) / 2)
                text.placeRelative(number.width + g, (h - text.height) / 2)
                end.placeRelative(width - end.width, (h - end.height) / 2)
            }
        } else {
            val text = textM.measure(loose.copy(maxWidth = (width - number.width - g).coerceAtLeast(0)))
            val first = maxOf(number.height, text.height)
            layout(width, first + g + end.height) {
                number.placeRelative(0, (first - number.height) / 2)
                text.placeRelative(number.width + g, (first - text.height) / 2)
                end.placeRelative(width - end.width, first + g)
            }
        }
    }
}

/** [count] segments (15 = one per stop by default); the first [done] are filled. */
@Composable
internal fun SegmentBar(done: Int, modifier: Modifier = Modifier, count: Int = TutorLessons.STOPS) {
    val colors = ChessTier.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(count) { i ->
            val fill = if (i < done) Modifier.background(colors.ink) else Modifier.hairline(colors.line, 1.dp)
            Box(Modifier.weight(1f).height(8.dp).then(fill))
        }
    }
}

@Composable
private fun LessonHeader(trail: TutorLessons, progress: LessonProgress, onBack: () -> Unit, stars: StarBook = StarBook()) {
    val colors = ChessTier.colors
    val current = (progress.completed + 1).coerceAtMost(TutorLessons.STOPS)
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("‹", Modifier.clickable(onClick = onBack).padding(end = 8.dp), style = ChessTier.type.plate.copy(fontSize = 28.sp), color = colors.ink)
            // The floor and Elo band of the trail's own tutor (#820), not Sarah's fixed "ANDAR 1 · ELO 0–400".
            val floorOf = Roster.byId(trail.tutorId)
            val kicker = floorOf?.let { stringResource(Res.string.intro_floor_elo, it.floor, it.eloMin, it.eloMax) } ?: stringResource(Res.string.lesson_kicker)
            Text(kicker, style = ChessTier.type.plate.copy(fontSize = 12.sp, lineHeight = (12 * LINE_LABEL).sp), color = colors.support)
        }
        Text(trail.theme, style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
        Text(
            stringResource(Res.string.lesson_progress, current, TutorLessons.STOPS),
            style = ChessTier.type.plate.copy(fontSize = 12.sp, lineHeight = (12 * LINE_LABEL).sp),
            color = colors.support,
        )
        SegmentBar(progress.completed)
        if (progress.completed > 0) {
            val total = stars.total(trail.tutorId); val max = StarBook.maxFor(trail.lessons.size)
            val a11y = stringResource(Res.string.stars_floor_total_a11y, total, max)
            Text(stringResource(Res.string.stars_floor_total, total, max), Modifier.semantics { contentDescription = a11y }, style = ChessTier.type.plate.copy(fontSize = 14.sp, lineHeight = (14 * LINE_LABEL).sp), color = colors.accent)
        }
    }
}

/** Last card of the list, titled "Desafio do(a) <Tutor(a)>" (#548): first of the list, locked until the 15 lessons are done, then "Desafiar". */
@Composable
fun ExamRow(title: String, tutorName: String, eloMin: Int, eloMax: Int, unlocked: Boolean, onChallenge: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val ink = if (unlocked) colors.ink else colors.support
    val surface = cardSurface(unlocked)
    Row(
        modifier.fillMaxWidth().then(surface).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = (16 * LINE_SPEECH).sp, fontWeight = FontWeight.SemiBold), color = ink)
            Text(stringResource(Res.string.lesson_exam_desc, tutorName), style = ChessTier.type.speech.copy(fontSize = 12.sp, lineHeight = (12 * LINE_SPEECH).sp), color = colors.support)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (unlocked) ChessButton(stringResource(Res.string.lesson_boss_challenge, tutorName), ButtonKind.Primary, onChallenge)
            Text(stringResource(Res.string.lesson_exam_elo, eloMin, eloMax), style = ChessTier.type.plate.copy(fontSize = 12.sp, lineHeight = (12 * LINE_LABEL).sp), color = ink)
        }
    }
}

/** Test tag of the "Primeiros passos" card of the list. */
const val FIRST_STEPS_CARD_TAG = "lessons-first-steps-card"

/** Lessons of one tutor (board 5b): the Dia da prova row on top, then lessons 15 to 1. */
@Composable
fun LessonsContent(
    trail: TutorLessons, progress: LessonProgress, onOpenStop: (Lesson) -> Unit, onBack: () -> Unit, onOpenBoss: () -> Unit = {},
    /** Sarah's trail only (#527): opens "Primeiros passos", the tutorial card that sits before the 15 lessons. */
    onOpenFirstSteps: (() -> Unit)? = null,
    /** A short line on top of the list (passing the "Já sei jogar" test lands here). */
    notice: String? = null,
    /** Debug `lessons/trail?scroll=top|bottom` (QA): opens the list at that end, with no auto-scroll to the next lesson and nothing for a script to swipe. */
    startAt: app.chesstier.qa.DebugListScroll? = null,
    /** Best stars per lesson and the floor total (AC-AUL-45). */
    stars: StarBook = StarBook(),
) {
    val colors = ChessTier.colors
    val play = stringResource(Res.string.lesson_play)
    val next = progress.nextToHighlight(trail)
    val scroll = rememberScrollState()
    var listTop by remember { mutableStateOf<Float?>(null) }
    var nextTop by remember { mutableStateOf<Float?>(null) }
    // Back from a finished lesson: roll to the one just unlocked (#531), keeping a little of the row above in view.
    val margin = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }
    // Once per highlighted lesson (#546): nextTop is a position in root, so it changes with every scrolled pixel and
    // must not be an effect key (that re-ran scrollTo and pinned the list to the highlight).
    var autoScrolledFor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(next, listTop != null, nextTop != null) {
        if (startAt != null) return@LaunchedEffect // the debug start decides where the list sits
        val top = listTop ?: return@LaunchedEffect
        val row = nextTop ?: return@LaunchedEffect
        if (autoScrolledFor == next) return@LaunchedEffect
        autoScrolledFor = next
        scroll.scrollTo((scroll.value + row - top - margin).toInt().coerceAtLeast(0))
    }
    if (startAt == app.chesstier.qa.DebugListScroll.BOTTOM) {
        // maxValue grows while the rows are measured (and with the font scale): follow it until it settles.
        LaunchedEffect(Unit) { snapshotFlow { scroll.maxValue }.collect { if (it > 0) scroll.scrollTo(it) } }
    }
    Column(Modifier.fillMaxWidth().onGloballyPositioned { listTop = it.positionInRoot().y }.verticalScroll(scroll)) {
        LessonHeader(trail, progress, onBack, stars)
        Column(Modifier.padding(start = 16.dp, end = 21.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val tutor = Roster.byId(trail.tutorId)
            if (notice != null) Text(notice, Modifier.fillMaxWidth().then(cardSurface(unlocked = true)).padding(12.dp), style = ChessTier.type.speech.copy(fontSize = 14.sp, lineHeight = (14 * LINE_SPEECH).sp, fontWeight = FontWeight.SemiBold), color = colors.ink)
            ExamRow(tutor?.let(::challengeCardTitle) ?: "Desafio ${trail.tutorName}", trail.tutorName, tutor?.eloMin ?: 0, tutor?.eloMax ?: 0, progress.examUnlocked(trail), onOpenBoss)
            trail.lessons.reversed().forEach { stop ->
                val state = progress.stateOf(trail, stop.number).toRow()
                LessonRow(
                    number = stop.number,
                    title = stop.name,
                    subtitle = stopSubtitle(trail, stop),
                    level = stop.level,
                    state = state,
                    kind = stop.kind.toRow(),
                    playLabel = play,
                    onClick = { onOpenStop(stop) },
                    kindLabel = lessonKindLabel(stop, state == LessonRowState.Done),
                    highlightLabel = if (stop.number == next) stringResource(Res.string.lesson_next_badge) else null,
                    stars = stars.of(trail.tutorId, stop.number),
                    modifier = if (stop.number == next) Modifier.onGloballyPositioned { nextTop = it.positionInRoot().y } else Modifier,
                )
            }
            if (onOpenFirstSteps != null) {
                LessonRow(
                    number = 0, mark = "★",
                    title = stringResource(Res.string.lesson_first_steps_title),
                    subtitle = stringResource(Res.string.lesson_first_steps_desc),
                    level = LessonLevel.EASY, showLevel = false,
                    state = if (progress.firstStepsDone) LessonRowState.Done else LessonRowState.Current,
                    kind = LessonRowKind.Puzzle, playLabel = play, onClick = onOpenFirstSteps,
                    modifier = Modifier.testTag(FIRST_STEPS_CARD_TAG),
                )
            }
            Text(stringResource(Res.string.lesson_note, trail.tutorName), Modifier.padding(top = 8.dp), style = ChessTier.type.speech.copy(fontSize = 13.sp, lineHeight = (13 * LINE_SPEECH).sp), color = colors.ink)
            Text(stringResource(Res.string.lesson_legend), Modifier.padding(bottom = 24.dp), style = ChessTier.type.speech.copy(fontSize = 12.sp, lineHeight = (12 * LINE_SPEECH).sp), color = colors.support)
        }
    }
}
