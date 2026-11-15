package app.chesstier.ui.lessons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.resources.*
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonLevel
import app.chesstier.lessons.LessonState
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.Lesson
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.dashedBorder
import org.jetbrains.compose.resources.stringResource

enum class TrailRowState { Done, Current, Locked }

enum class TrailRowKind { Puzzle, Game }

private const val SECTION_SIZE = 5
private val NUMBER_FRAME = 44.dp

private fun LessonState.toRow() = when (this) {
    LessonState.DONE -> TrailRowState.Done
    LessonState.CURRENT -> TrailRowState.Current
    LessonState.LOCKED -> TrailRowState.Locked
}

private fun LessonFormat.toRow() = if (this is LessonFormat.Puzzles) TrailRowKind.Puzzle else TrailRowKind.Game

private fun LessonLevel.dots(): String = "●".repeat(ordinal + 1) + "○".repeat(LessonLevel.entries.size - ordinal - 1)

/** One stop of the trail ("Linha da trilha" of the design). Current and done rows react to taps (done = replay); locked ones do not. */
@Composable
fun TrailRow(
    number: Int,
    title: String,
    subtitle: String,
    level: LessonLevel,
    state: TrailRowState,
    kind: TrailRowKind,
    playLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessTier.colors
    val locked = state == TrailRowState.Locked
    val tap = if (state != TrailRowState.Locked) Modifier.clickable(onClick = onClick) else Modifier
    val surface = when (state) {
        TrailRowState.Current -> Modifier.background(colors.bubble).hairline(colors.ink)
        TrailRowState.Done -> Modifier.hairline(colors.line)
        TrailRowState.Locked -> Modifier.dashedBorder(colors.support)
    }
    val ink = if (locked) colors.support else colors.ink
    Row(
        modifier.fillMaxWidth().then(surface).then(tap).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The number sits with the icon: puzzle stops show a square frame, game stops a filled one.
        val frame = if (kind == TrailRowKind.Puzzle) Modifier.hairline(ink) else Modifier.background(ink)
        Box(Modifier.size(NUMBER_FRAME).then(frame), contentAlignment = Alignment.Center) {
            val text = if (state == TrailRowState.Done) stringResource(Res.string.trail_done_mark) else number.toString()
            val numberColor = if (kind == TrailRowKind.Puzzle) ink else colors.background
            Text(text, style = ChessTier.type.plate.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), color = numberColor)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = ChessTier.type.speech.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = ink)
            Text(subtitle, style = ChessTier.type.speech.copy(fontSize = 12.sp), color = colors.support)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (state == TrailRowState.Current) {
                ChessButton(playLabel, ButtonKind.Primary, onClick)
            }
            Text(level.dots(), style = ChessTier.type.plate.copy(fontSize = 12.sp), color = ink)
        }
    }
}

/** 15 segments, one per stop; the first [done] are filled. */
@Composable
private fun SegmentBar(done: Int, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(TutorLessons.STOPS) { i ->
            val fill = if (i < done) Modifier.background(colors.ink) else Modifier.hairline(colors.line, 1.dp)
            Box(Modifier.weight(1f).height(8.dp).then(fill))
        }
    }
}

@Composable
private fun TrailHeader(trail: TutorLessons, progress: LessonProgress, onBack: () -> Unit, onOpenBoss: () -> Unit) {
    val colors = ChessTier.colors
    val section = (progress.completed.coerceAtMost(TutorLessons.STOPS - 1)) / SECTION_SIZE + 1
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("‹", Modifier.clickable(onClick = onBack).padding(end = 8.dp), style = ChessTier.type.plate.copy(fontSize = 28.sp), color = colors.ink)
            Text(stringResource(Res.string.trail_kicker), style = ChessTier.type.plate.copy(fontSize = 12.sp), color = colors.support)
            Spacer(Modifier.weight(1f))
            Text(stringResource(Res.string.trail_provisional), style = ChessTier.type.plate.copy(fontSize = 12.sp), color = colors.support)
        }
        Text(trail.theme, style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
        Text(
            stringResource(Res.string.trail_progress, progress.completed, TutorLessons.STOPS, section),
            style = ChessTier.type.plate.copy(fontSize = 12.sp),
            color = colors.support,
        )
        SegmentBar(progress.completed)
        if (progress.examUnlocked(trail)) {
            Column(Modifier.fillMaxWidth().dashedBorder(colors.ink).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.trail_boss_ready, trail.tutorName), style = ChessTier.type.plate.copy(fontSize = 16.sp), color = colors.ink)
                ChessButton(stringResource(Res.string.trail_boss_challenge, trail.tutorName), ButtonKind.Primary, onOpenBoss, Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth().dashedBorder(colors.support).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("?", style = ChessTier.type.characterName.copy(fontSize = 28.sp), color = colors.support)
                Column {
                    Text(stringResource(Res.string.trail_boss_name), style = ChessTier.type.plate.copy(fontSize = 16.sp), color = colors.ink)
                    Text(stringResource(Res.string.trail_boss_hint), style = ChessTier.type.speech.copy(fontSize = 12.sp), color = colors.support)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(section: Int, progress: LessonProgress) {
    val colors = ChessTier.colors
    val names = listOf(Res.string.trail_section_1, Res.string.trail_section_2, Res.string.trail_section_3)
    val last = section * SECTION_SIZE
    val done = (progress.completed - (section - 1) * SECTION_SIZE).coerceIn(0, SECTION_SIZE)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            stringResource(Res.string.trail_section, section, stringResource(names[section - 1])),
            style = ChessTier.type.plate.copy(fontSize = 12.sp),
            color = colors.ink,
        )
        Text(stringResource(Res.string.trail_section_count, done, SECTION_SIZE, last), style = ChessTier.type.plate.copy(fontSize = 12.sp), color = colors.support)
    }
}

/** Neighbourhood trail screen (board 2i): stops 15 to 1 from the top, in three sections of five. */
@Composable
fun LessonsContent(trail: TutorLessons, progress: LessonProgress, onOpenStop: (Lesson) -> Unit, onBack: () -> Unit, onOpenBoss: () -> Unit = {}) {
    val colors = ChessTier.colors
    val play = stringResource(Res.string.trail_play)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        TrailHeader(trail, progress, onBack, onOpenBoss)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            trail.lessons.reversed().forEach { stop ->
                if (stop.number % SECTION_SIZE == 0) SectionHeader(stop.number / SECTION_SIZE, progress)
                TrailRow(
                    number = stop.number,
                    title = stop.name,
                    subtitle = stopSubtitle(stop),
                    level = stop.level,
                    state = progress.stateOf(trail, stop.number).toRow(),
                    kind = stop.kind.toRow(),
                    playLabel = play,
                    onClick = { onOpenStop(stop) },
                )
            }
            Text(stringResource(Res.string.trail_note), Modifier.padding(top = 8.dp), style = ChessTier.type.speech.copy(fontSize = 13.sp), color = colors.ink)
            Text(stringResource(Res.string.trail_legend), Modifier.padding(bottom = 24.dp), style = ChessTier.type.speech.copy(fontSize = 12.sp), color = colors.support)
        }
    }
}
