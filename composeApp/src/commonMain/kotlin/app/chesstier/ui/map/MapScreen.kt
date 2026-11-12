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
import app.chesstier.map.MapStopUi
import app.chesstier.map.MapUiState
import app.chesstier.map.StopStatus
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.resources.map_beaten_lead
import app.chesstier.resources.map_challenge
import app.chesstier.resources.map_elo_band
import app.chesstier.resources.map_here_lead
import app.chesstier.resources.map_plate
import app.chesstier.resources.map_rematch
import app.chesstier.resources.map_stop_beaten
import app.chesstier.resources.map_stop_caption
import app.chesstier.resources.map_stop_current
import app.chesstier.resources.map_stop_locked
import app.chesstier.resources.map_title_italic
import app.chesstier.resources.map_title_lead
import app.chesstier.resources.map_train
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.MapStop
import app.chesstier.ui.kit.MapStopState
import org.jetbrains.compose.resources.stringResource

/** Sage green of the insignia diamond until each opponent supplies its own board colour. */
private val InsigniaFill = Color(0xFF8FA58B)
private val TrailWidth = 48.dp

/**
 * The city: one stop per opponent, floor 1 at the bottom. Opens scrolled to the current stop.
 * [onTrain] and [onChallenge] receive the opponent id; App opens the opponent intro first, whose choices lead to Training and Match.
 * [onListState] exposes the scroll state to tests.
 */
@Composable
fun MapScreen(
    journey: JourneyProgress,
    onTrain: (opponentId: String) -> Unit,
    onChallenge: (opponentId: String) -> Unit,
    modifier: Modifier = Modifier,
    onListState: (LazyListState) -> Unit = {},
) {
    val initial = remember(journey) { MapUiState.from(journey) }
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
                    isLast = stop.floor == state.stops.size,
                    expanded = stop.floor == state.selected.floor,
                    onTap = { selectedFloor = state.select(stop.floor).selectedFloor },
                    onTrain = { onTrain(stop.opponent.id) },
                    onChallenge = { onChallenge(stop.opponent.id) },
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
    isLast: Boolean,
    expanded: Boolean,
    onTap: () -> Unit,
    onTrain: () -> Unit,
    onChallenge: () -> Unit,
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
            Modifier.width(TrailWidth + 16.dp).fillMaxHeight().trail(colors.ink, isLast).padding(start = 16.dp, top = 12.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Box(Modifier.background(colors.background)) { MapStop(stop.floor, stop.status.toKit()) }
        }
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
            StopHeader(stop, neighborhood, tap)
            if (expanded) StopCard(stop, onTrain, onChallenge)
        }
    }
}

@Composable
private fun StopHeader(stop: MapStopUi, neighborhood: String, tap: Modifier) {
    val colors = ChessTier.colors
    val locked = stop.status == StopStatus.Locked
    val heading = if (locked) colors.support else colors.ink
    val theme = opponentString("opponent_${stop.opponent.id}_theme")
    val caption = stringResource(Res.string.map_stop_caption, stop.opponent.name, theme)
    val elo = stringResource(Res.string.map_elo_band, stop.opponent.eloMin, stop.opponent.eloMax)
    Column(tap.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                neighborhood,
                style = ChessTier.type.speech.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = heading,
                modifier = Modifier.weight(1f),
            )
            Text(elo, style = ChessTier.type.plate, color = if (locked) colors.support else colors.ink)
            if (stop.status == StopStatus.Beaten) {
                Box(Modifier.padding(start = 12.dp)) { Badge(BadgeState.Earned(InsigniaFill), size = 40.dp) }
            }
        }
        Text(caption, style = ChessTier.type.action.copy(fontSize = 15.sp), color = if (locked) colors.support else colors.ink)
    }
}

@Composable
private fun StopCard(stop: MapStopUi, onTrain: () -> Unit, onChallenge: () -> Unit) {
    val actions = stop.actions ?: return
    val colors = ChessTier.colors
    val subject = opponentString("opponent_${stop.opponent.id}_subject")
    val message = if (actions.isRematch) {
        AnnotatedString(stringResource(Res.string.map_beaten_lead, stop.opponent.name))
    } else {
        buildAnnotatedString {
            append(stringResource(Res.string.map_here_lead, stop.opponent.name))
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(subject) }
            append(".")
        }
    }
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().hairline(colors.ink).background(colors.bubble)) {
        Text(message, style = ChessTier.type.speech, color = colors.ink, modifier = Modifier.padding(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            ChessButton(stringResource(Res.string.map_train), ButtonKind.Primary, onTrain, Modifier.weight(1f))
            ChessButton(
                stringResource(if (actions.isRematch) Res.string.map_rematch else Res.string.map_challenge),
                if (actions.challengeEnabled) ButtonKind.Secondary else ButtonKind.Locked,
                onChallenge,
                Modifier.weight(1f),
            )
        }
    }
}

/** Ink thread behind the stops; the ends stop at the first and last stop. */
private fun Modifier.trail(color: Color, isLast: Boolean): Modifier = drawBehind {
    val x = 16.dp.toPx() + 24.dp.toPx()
    val top = if (isLast) 12.dp.toPx() + 24.dp.toPx() else 0f
    drawLine(color, Offset(x, top), Offset(x, size.height), strokeWidth = HAIRLINE_WIDTH.toPx())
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
 * [onTrain] and [onChallenge] receive the opponent id; App opens the opponent intro first, whose choices lead to Training and Match.
    val journey by facade.journey.collectAsState()
    key(journey) { MapScreen(journey, onTrain, onChallenge) }
}
