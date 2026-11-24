package app.chesstier.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Opponent
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.resources.training_back
import app.chesstier.resources.training_challenge_cta
import app.chesstier.resources.training_challenge_locked
import app.chesstier.resources.training_challenge_open
import app.chesstier.resources.training_challenge_title
import app.chesstier.resources.training_continue
import app.chesstier.resources.training_lesson_current
import app.chesstier.resources.training_lesson_done
import app.chesstier.resources.training_lesson_locked
import app.chesstier.resources.training_plate
import app.chesstier.resources.training_positions
import app.chesstier.resources.training_positions_progress
import app.chesstier.resources.training_short_game
import app.chesstier.resources.training_soon
import app.chesstier.resources.training_start
import app.chesstier.training.Lesson
import app.chesstier.training.LessonKind
import app.chesstier.training.LessonRow
import app.chesstier.training.LessonStatus
import app.chesstier.training.TrainingUiState
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.SpeechBubble
import app.chesstier.ui.kit.dashedBorder
import org.jetbrains.compose.resources.stringResource

/**
 * [onStartLesson] is the port to the lesson executor: it receives the lesson to run; the executor reports each
 * finished position through `TrainingFacade.completeLessonPosition`.
 */
class TrainingActions(
    val onBack: () -> Unit,
    val onStartLesson: (Lesson) -> Unit,
    val onChallenge: () -> Unit,
)

/** The opponent whose floor the player is on; falls back to floor 1. */
fun currentOpponentId(journey: JourneyProgress): String = (Roster.forFloor(journey.currentFloor) ?: Roster.all.first()).id

@Composable
fun TrainingScreen(facade: TrainingFacade, opponentId: String, actions: TrainingActions, modifier: Modifier = Modifier) {
    val journey by facade.journey.collectAsState()
    val positions by facade.lessonPositions.collectAsState()
    val opponent = Roster.byId(opponentId) ?: Roster.all.first()
    val state = remember(opponent, journey, positions) {
        TrainingUiState.from(opponent, journey.floor(opponent.floor) ?: FloorProgress.Locked, positions)
    }
    if (state == null) TrainingSoon(opponent, actions.onBack, modifier) else TrainingContent(state, actions, modifier)
}

@Composable
fun TrainingContent(state: TrainingUiState, actions: TrainingActions, modifier: Modifier = Modifier) {
    val name = state.opponent.name
    Column(modifier.fillMaxSize()) {
        TopBar(name, actions.onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                opponentString("opponent_${state.opponent.id}_subject"),
                style = ChessTier.type.speech.copy(fontSize = 30.sp, lineHeight = 38.sp),
                color = ChessTier.colors.ink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            CharacterLine(state.opponent)
            Box(Modifier.fillMaxWidth().height(2.dp).background(ChessTier.colors.ink))
            state.rows.forEach { LessonRowItem(it, name, actions.onStartLesson) }
        }
        ChallengeFooter(state, actions.onChallenge)
    }
}

@Composable
private fun TrainingSoon(opponent: Opponent, onBack: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        TopBar(opponent.name, onBack)
        Text(
            stringResource(Res.string.training_soon),
            style = ChessTier.type.speech,
            color = ChessTier.colors.support,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
internal fun TopBar(name: String, onBack: () -> Unit) {
    val back = stringResource(Res.string.training_back)
    // A Row, so the title never goes under the back button in a narrow panel (landscape, #570).
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.defaultMinSize(48.dp, 48.dp)
                .semantics { contentDescription = back }
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { LineIcon(LineIconKind.Back, ChessTier.colors.ink, size = 24.dp) }
        Text(
            stringResource(Res.string.training_plate, name.uppercase()),
            Modifier.weight(1f).padding(horizontal = 4.dp),
            style = ChessTier.type.plate,
            color = ChessTier.colors.ink,
            textAlign = TextAlign.Center,
        )
        androidx.compose.foundation.layout.Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun CharacterLine(opponent: Opponent) {
    val colors = ChessTier.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        // No versioned portrait art yet: a dashed placeholder with the name.
        Box(Modifier.size(width = 72.dp, height = 84.dp).dashedBorder(colors.ink), contentAlignment = Alignment.Center) {
            Text(opponent.name, style = ChessTier.type.action.copy(fontSize = 14.sp), color = colors.ink)
        }
        Box(Modifier.weight(1f).padding(start = 8.dp)) {
            SpeechBubble(text = opponentString("opponent_${opponent.id}_training_line"), hasMore = false)
        }
    }
}

@Composable
private fun LessonRowItem(row: LessonRow, characterName: String, onStart: (Lesson) -> Unit) {
    val colors = ChessTier.colors
    val lesson = row.lesson
    val title = lessonString(lesson.titleKey)
    val label = stringResource(
        when (row.status) {
            LessonStatus.Done -> Res.string.training_lesson_done
            is LessonStatus.InProgress -> Res.string.training_lesson_current
            LessonStatus.Locked -> Res.string.training_lesson_locked
        },
        lesson.number,
        title,
    )
    val current = row.status is LessonStatus.InProgress
    val muted = row.status == LessonStatus.Locked
    val background = if (current) Modifier.background(colors.bubble) else Modifier
    Row(
        Modifier.fillMaxWidth().then(background).divider(colors.line)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LessonMarker(lesson.number, row.status)
        Column(Modifier.weight(1f)) {
            Text(title, style = ChessTier.type.action.copy(fontSize = 18.sp), color = if (muted) colors.support else colors.ink)
            Text(subtitle(row, characterName), style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp), color = colors.support)
        }
        if (current) {
            val started = (row.status as LessonStatus.InProgress).positionsDone > 0
            ChessButton(
                stringResource(if (started) Res.string.training_continue else Res.string.training_start),
                ButtonKind.Primary,
                { onStart(lesson) },
                Modifier.width(IntrinsicButtonWidth),
            )
        }
    }
}

private val IntrinsicButtonWidth = 132.dp

@Composable
private fun subtitle(row: LessonRow, characterName: String): String = when (val status = row.status) {
    is LessonStatus.InProgress -> when (val kind = row.lesson.kind) {
        is LessonKind.Positions ->
            if (status.positionsDone > 0) stringResource(Res.string.training_positions_progress, status.positionsDone, kind.count)
            else stringResource(Res.string.training_positions, kind.count)
        LessonKind.ShortGame -> stringResource(Res.string.training_short_game, characterName)
    }
    LessonStatus.Done, LessonStatus.Locked -> when (val kind = row.lesson.kind) {
        is LessonKind.Positions -> stringResource(Res.string.training_positions, kind.count)
        LessonKind.ShortGame -> stringResource(Res.string.training_short_game, characterName)
    }
}

@Composable
private fun LessonMarker(number: Int, status: LessonStatus) {
    val colors = ChessTier.colors
    val box = Modifier.size(36.dp)
    when (status) {
        LessonStatus.Done -> Box(box.background(colors.ink), contentAlignment = Alignment.Center) {
            Text("✓", style = ChessTier.type.action.copy(fontSize = 18.sp), color = colors.background)
        }
        is LessonStatus.InProgress -> Box(box.hairline(colors.ink), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = ChessTier.type.action.copy(fontSize = 18.sp), color = colors.ink)
        }
        LessonStatus.Locked -> Box(box.dashedBorder(colors.support), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = ChessTier.type.action.copy(fontSize = 18.sp), color = colors.support)
        }
    }
}

@Composable
private fun ChallengeFooter(state: TrainingUiState, onChallenge: () -> Unit) {
    val colors = ChessTier.colors
    val open = state.challengeOpen
    val frame = if (open) Modifier.hairline(colors.ink) else Modifier.dashedBorder(colors.support)
    Row(
        Modifier.fillMaxWidth().padding(16.dp).then(frame).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LineIcon(LineIconKind.Diamond, if (open) colors.ink else colors.support, size = 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.training_challenge_title), style = ChessTier.type.action.copy(fontSize = 18.sp), color = colors.ink)
            Text(
                if (open) stringResource(Res.string.training_challenge_open)
                else stringResource(Res.string.training_challenge_locked, state.lessonsToOpen, state.total),
                style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp),
                color = colors.support,
            )
            if (open) {
                ChessButton(stringResource(Res.string.training_challenge_cta), ButtonKind.Primary, onChallenge, Modifier.fillMaxWidth())
            }
        }
    }
}

/** Hairline under a row, in the theme's line colour. */
private fun Modifier.divider(color: androidx.compose.ui.graphics.Color): Modifier = drawBehind {
    val y = size.height - 0.5f
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
}

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
private fun opponentString(key: String): String = Res.allStringResources[key]?.let { stringResource(it) } ?: key

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
internal fun lessonString(key: String): String = Res.allStringResources[key]?.let { stringResource(it) } ?: key
