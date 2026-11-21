package app.chesstier.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Opponent
import app.chesstier.journey.OpponentBoards
import app.chesstier.map.MapStopUi
import app.chesstier.map.MapUiState
import app.chesstier.map.StopStatus
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.resources.map_beaten_lead
import app.chesstier.resources.map_elo_band
import app.chesstier.resources.map_here_lessons
import app.chesstier.resources.map_hidden_caption
import app.chesstier.resources.map_lesson_link
import app.chesstier.resources.map_plate
import app.chesstier.resources.map_stop_beaten
import app.chesstier.resources.map_stop_caption
import app.chesstier.resources.map_stop_current
import app.chesstier.resources.map_stop_locked
import app.chesstier.resources.map_title_italic
import app.chesstier.resources.map_title_lead
import app.chesstier.ui.ChessTier
import app.chesstier.ui.ChessTierColors
import app.chesstier.ui.NightColors
import app.chesstier.journey.FloorProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.FloorOneGuide
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.hairline
import app.chesstier.ui.badge.InsigniaImages
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.MapStop
import app.chesstier.ui.kit.MapStopState
import org.jetbrains.compose.resources.stringResource

private val TrailWidth = 48.dp

/** Locked stops read lighter than the support grey: a dimmed [ChessTierColors.support], not a new colour. */
private const val LOCKED_TEXT_ALPHA = 0.6f

/** The won insignia is painted with the opponent's dark board square, so it follows the opponent and day/night. */
internal fun insigniaColor(opponent: Opponent, night: Boolean): Color =
    Color(OpponentBoards.forOpponent(opponent).skin.colors(night).dark)

/**
 * The city: one stop per opponent, floor 1 at the bottom. Opens scrolled to the current stop.
 * The Aulas map never opens an opponent intro: the stop card opens the trail, and only the finished trail reveals the boss (LessonProgress.bossIntro).
 * [onListState] exposes the scroll state to tests.
 */
@Composable
fun LessonsMapScreen(
    journey: JourneyProgress,
    onOpenLessons: () -> Unit,
    modifier: Modifier = Modifier,
    onListState: (LazyListState) -> Unit = {},
    trail: LessonProgress = LessonProgress(),
    lessons: LessonsProgress = LessonsProgress(),
    onOpenTutor: (String) -> Unit = {},
) {
    val initial = remember(journey, trail) { MapUiState.from(journey) }
    var selectedFloor by rememberSaveable(journey) { mutableIntStateOf(initial.selectedFloor) }
    val state = initial.select(selectedFloor)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initial.initialScrollIndex)
    LaunchedEffect(listState) { onListState(listState) }

    Column(modifier.fillMaxSize()) {
        MapHeader()
        Box(Modifier.fillMaxWidth().height(HAIRLINE_WIDTH).background(ChessTier.colors.ink))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, reverseLayout = true) {
            items(state.stops, key = { it.floor }) { stop ->
                StopRow(
                    stop = stop,
                    expanded = stop.floor == state.selected.floor,
                    onTap = { selectedFloor = state.select(stop.floor).selectedFloor },
                    trail = if (stop.opponent.id == TutorLessons.SARAH.tutorId) trail else lessons.of(stop.opponent.id),
                    onOpenLessons = if (stop.opponent.id == TutorLessons.SARAH.tutorId) onOpenLessons else ({ onOpenTutor(stop.opponent.id) }),
                )
            }
        }
    }
}

@Composable
private fun MapHeader() {
    val title = buildAnnotatedString {
        append(stringResource(Res.string.map_title_lead))
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(stringResource(Res.string.map_title_italic)) }
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)) {
        Text(stringResource(Res.string.map_plate), style = ChessTier.type.plate, color = ChessTier.colors.support)
        Text(title, style = ChessTier.type.speech.copy(fontSize = 32.sp, lineHeight = 38.sp), color = ChessTier.colors.ink)
    }
}

@Composable
private fun StopRow(
    stop: MapStopUi,
    expanded: Boolean,
    onTap: () -> Unit,
    trail: LessonProgress,
    onOpenLessons: () -> Unit,
) {
    val colors = ChessTier.colors
    val neighborhood = opponentString("opponent_${stop.opponent.id}_neighborhood")
    val stateLabel = stringResource(
        when (stop.status) {
            StopStatus.Beaten -> Res.string.map_stop_beaten
            StopStatus.Current -> Res.string.map_stop_current
            StopStatus.Locked -> Res.string.map_stop_locked
        },
        stop.floor,
        neighborhood,
    )
    val tap = if (stop.canOpen) Modifier.clickable(role = Role.Button, onClick = onTap) else Modifier
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) { contentDescription = stateLabel }) {
        Box(
            Modifier.width(TrailWidth + 16.dp).fillMaxHeight().trail(colors.ink).padding(start = 16.dp, top = 12.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Box(Modifier.background(colors.background)) { MapStop(stop.floor, stop.status.toKit()) }
        }
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
            StopHeader(stop, neighborhood, tap, mapSpeakerName(stop, trail))
            if (expanded) StopCard(stop, trail, onOpenLessons)
        }
    }
}

@Composable
private fun StopHeader(stop: MapStopUi, neighborhood: String, tap: Modifier, speakerName: String) {
    val colors = ChessTier.colors
    val locked = stop.status == StopStatus.Locked
    val muted = colors.support.copy(alpha = LOCKED_TEXT_ALPHA)
    val heading = if (locked) muted else colors.ink
    val night = colors === NightColors
    val theme = opponentString("opponent_${stop.opponent.id}_theme")
    val caption = if (stop.revealed) stringResource(Res.string.map_stop_caption, speakerName, theme) else stringResource(Res.string.map_hidden_caption, opponentString("opponent_${stop.opponent.id}_hint"))
    val elo = stringResource(Res.string.map_elo_band, stop.opponent.eloMin, stop.opponent.eloMax)
    Column(tap.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                neighborhood,
                style = ChessTier.type.speech.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = heading,
                modifier = Modifier.weight(1f),
            )
            Text(elo, style = ChessTier.type.plate, color = heading)
            if (stop.status == StopStatus.Beaten) {
                Box(Modifier.padding(start = 12.dp)) { Badge(BadgeState.Earned(insigniaColor(stop.opponent, night), InsigniaImages.small(stop.opponent.id)), size = 40.dp) }
            }
        }
        Text(caption, style = ChessTier.type.action.copy(fontSize = 15.sp), color = heading)
    }
}

/** Whole card opens the tutor's lessons. Floors whose tutor has no lessons yet show just their header. */
@Composable
private fun StopCard(stop: MapStopUi, trail: LessonProgress, onOpenLessons: () -> Unit) {
    val hasLessons = TutorLessons.all.firstOrNull { it.tutorId == stop.opponent.id }?.lessons?.isNotEmpty() == true
    if (stop.actions == null || !hasLessons) return
    val colors = ChessTier.colors
    val message = AnnotatedString(
        stringResource(if (stop.progress == FloorProgress.Won) Res.string.map_beaten_lead else Res.string.map_here_lessons, mapSpeakerName(stop, trail)),
    )
    val link = stringResource(Res.string.map_lesson_link, (trail.completed + 1).coerceAtMost(TutorLessons.STOPS), TutorLessons.STOPS)
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().hairline(colors.ink).background(colors.bubble)
            .clickable(role = Role.Button, onClick = onOpenLessons),
    ) {
        Text(message, style = ChessTier.type.speech, color = colors.ink, modifier = Modifier.padding(16.dp))
        Box(Modifier.fillMaxWidth().height(HAIRLINE_WIDTH).background(colors.ink))
        Text(link, style = ChessTier.type.action, color = colors.ink, modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp))
    }
}

/** Continuous ink thread behind the stops; it runs up to the header above the last stop. */
private fun Modifier.trail(color: Color): Modifier = drawBehind {
    val x = 16.dp.toPx() + 24.dp.toPx()
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = HAIRLINE_WIDTH.toPx())
}

private fun StopStatus.toKit() = when (this) {
    StopStatus.Beaten -> MapStopState.Beaten
    StopStatus.Current -> MapStopState.Current
    StopStatus.Locked -> MapStopState.Locked
}

/** Opponent text lives in string resources keyed by the roster's resource names. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
internal fun opponentString(key: String): String =
    Res.allStringResources[key]?.let { stringResource(it) } ?: key

/** Shows the map for the facade's journey; the screen is rebuilt when the journey loads so it starts scrolled to the current floor. */
@Composable
fun LessonsMapTab(facade: app.chesstier.TrainingFacade, onOpenLessons: () -> Unit, onOpenTutor: (String) -> Unit = {}) {
    val journey by facade.journey.collectAsState()
    val trail by facade.trail.collectAsState()
    val lessons by facade.tutorLessons.collectAsState()
    key(journey, lessons) { LessonsMapScreen(journey, onOpenLessons, trail = trail, lessons = lessons, onOpenTutor = onOpenTutor) }
}

/** Floor 1 is taught by Tutor Tássio until exam day; only then does the map name Sarah (#528). Other floors keep their opponent. */
internal fun mapSpeakerName(stop: MapStopUi, trail: LessonProgress): String =
    if (stop.opponent.id == FloorOneGuide.SARAH.id) FloorOneGuide.speaker(trail).name else stop.opponent.name
