package app.chesstier.ui.home

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.chesstier.TrainingFacade
import app.chesstier.home.BadgeSlot
import app.chesstier.home.HomeUiState
import app.chesstier.home.LastGame
import app.chesstier.home.LastGameOutcome
import app.chesstier.journey.LESSONS_PER_FLOOR
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.home_badges_count
import app.chesstier.resources.home_badges_title
import app.chesstier.resources.home_challenge
import app.chesstier.resources.home_chapter_plate
import app.chesstier.resources.home_continue_training
import app.chesstier.resources.home_greeting_anonymous
import app.chesstier.resources.home_greeting_named
import app.chesstier.resources.home_in_progress_many
import app.chesstier.resources.home_in_progress_none
import app.chesstier.resources.home_in_progress_one
import app.chesstier.resources.home_lesson_progress
import app.chesstier.resources.home_menu
import app.chesstier.resources.home_outcome_draw
import app.chesstier.resources.home_outcome_loss
import app.chesstier.resources.home_outcome_win
import app.chesstier.resources.home_review_last
import app.chesstier.resources.home_review_last_one
import app.chesstier.resources.home_review_last_vs
import app.chesstier.resources.home_review_last_vs_one
import app.chesstier.resources.home_review_none
import app.chesstier.resources.home_review_title
import app.chesstier.resources.home_tier_elo
import app.chesstier.resources.home_trainings_many
import app.chesstier.resources.home_trainings_names
import app.chesstier.resources.home_trainings_pair
import app.chesstier.resources.home_trainings_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.LineIcon
import app.chesstier.ui.NightColors
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.dashedBorder
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Screen actions of Início. Kept apart from the state so the content stays free of navigation. `onMenu` has no destination until board #126. */
class HomeHubActions(
    val onMenu: () -> Unit,
    val onContinueTraining: () -> Unit,
    val onChallenge: () -> Unit,
    val onTrainings: (opponentId: String) -> Unit,
    val onReviewGames: () -> Unit,
)

/** Início hub (board 2a): reads the facade, derives [HomeUiState] and delegates drawing to [HomeHubContent]. */
@Composable
fun HomeHubScreen(facade: TrainingFacade, actions: HomeHubActions, modifier: Modifier = Modifier) {
    val profile by facade.profile.collectAsState()
    val journey by facade.journey.collectAsState()
    val games by facade.recentGames.collectAsState()
    val positions by facade.lessonPositions.collectAsState()
    val state = remember(profile, journey, games, positions) { HomeUiState.from(profile, journey, games.firstOrNull(), positions) }
    HomeHubContent(state, actions, modifier)
}

@Composable
fun HomeHubContent(state: HomeUiState, actions: HomeHubActions, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Header(state, actions.onMenu)
        ChapterCard(state, actions)
        BadgesStrip(state)
        LinkList(state, actions)
    }
}

@Composable
private fun Header(state: HomeUiState, onMenu: () -> Unit) {
    val menuLabel = stringResource(Res.string.home_menu)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.home_tier_elo, state.tier, state.elo),
                style = ChessTier.type.plate.copy(color = ChessTier.colors.support),
            )
            Text(greeting(state.playerName), style = ChessTier.type.speech.copy(fontSize = 36.sp, lineHeight = 44.sp, color = ChessTier.colors.ink))
        }
        Box(
            Modifier.size(56.dp).hairline(ChessTier.colors.ink)
                .semantics { contentDescription = menuLabel }
                .clickable(role = Role.Button, onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) { Dots(ChessTier.colors.ink) }
    }
}

@Composable
private fun Dots(color: Color) {
    Canvas(Modifier.size(24.dp, 8.dp)) {
        for (i in 0..2) drawCircle(color, radius = 2.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width * (0.15f + 0.35f * i), size.height / 2))
    }
}

/** "Oi, Name." with the name in italics; no name, no vocative. */
@Composable
private fun greeting(name: String): AnnotatedString {
    if (name.isBlank()) return AnnotatedString(stringResource(Res.string.home_greeting_anonymous))
    val text = stringResource(Res.string.home_greeting_named, name)
    return buildAnnotatedString {
        val start = text.indexOf(name)
        append(text.substring(0, start))
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(name) }
        append(text.substring(start + name.length))
    }
}

@Composable
private fun ChapterCard(state: HomeUiState, actions: HomeHubActions) {
    val colors = ChessTier.colors
    val chapter = state.chapter
    val opponent = chapter.opponent
    Column(Modifier.fillMaxWidth().hairline(colors.ink)) {
        Row(Modifier.background(colors.bubble).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Pending #127: portrait art (pose "Perfil") is not in the repo yet: dashed placeholder with the character name.
            Box(Modifier.size(width = 100.dp, height = 124.dp).dashedBorder(colors.ink), contentAlignment = Alignment.Center) {
                Text(opponent.name, style = ChessTier.type.plate.copy(color = colors.ink))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.home_chapter_plate, opponent.floor, neighborhood(opponent.id).let { stringResource(it) }.uppercase()),
                    style = ChessTier.type.plate.copy(color = colors.support),
                )
                Text(opponent.name, style = ChessTier.type.speech.copy(fontSize = 34.sp, lineHeight = 38.sp, color = colors.ink))
                Text(
                    stringResource(Res.string.home_lesson_progress, stringResource(subject(opponent.id)), chapter.currentLesson, LESSONS_PER_FLOOR),
                    style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp, color = colors.ink),
                )
                Box(Modifier.height(8.dp))
                LessonSegments(chapter.lessonsDone)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            ChessButton(stringResource(Res.string.home_continue_training), ButtonKind.Primary, actions.onContinueTraining, Modifier.weight(1f).fillMaxWidth())
            ChessButton(
                stringResource(Res.string.home_challenge),
                if (chapter.challengeOpen) ButtonKind.Secondary else ButtonKind.Locked,
                actions.onChallenge,
                Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LessonSegments(done: Int) {
    val colors = ChessTier.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(LESSONS_PER_FLOOR) { i ->
            val segment = Modifier.weight(1f).height(14.dp)
            Box(if (i < done) segment.background(colors.ink) else segment.hairline(colors.ink, 1.dp))
        }
    }
}

@Composable
private fun BadgesStrip(state: HomeUiState) {
    val colors = ChessTier.colors
    val night = colors === NightColors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.home_badges_title), style = ChessTier.type.plate.copy(color = colors.ink))
            Text(
                stringResource(Res.string.home_badges_count, state.earnedCount, Roster.FLOORS),
                style = ChessTier.type.action.copy(fontSize = 14.sp, color = colors.ink),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            state.badges.forEach { slot -> Badge(badgeState(slot, night), size = 28.dp) }
        }
    }
}

private fun badgeState(slot: BadgeSlot, night: Boolean): BadgeState = when (slot) {
    is BadgeSlot.Earned -> {
        val opponent = checkNotNull(Roster.byId(slot.opponentId)) { "unknown opponent ${slot.opponentId}" }
        BadgeState.Earned(Color(OpponentBoards.forOpponent(opponent).skin.colors(night).dark))
    }
    BadgeSlot.InPlay -> BadgeState.InPlay
    BadgeSlot.Locked -> BadgeState.Locked
}

@Composable
private fun LinkList(state: HomeUiState, actions: HomeHubActions) {
    val colors = ChessTier.colors
    Column {
        Box(Modifier.fillMaxWidth().height(HAIRLINE_WIDTH).background(colors.ink))
        LinkRow(stringResource(Res.string.home_trainings_title), trainingsSubtitle(state)) { actions.onTrainings(state.trainings.resumeOpponentId) }
        state.lastGame.let { last ->
            LinkRow(
                stringResource(Res.string.home_review_title),
                last?.let { reviewSubtitle(it) } ?: stringResource(Res.string.home_review_none),
                actions.onReviewGames.takeIf { last != null },
            )
        }
        // Missions row stays hidden: there is no missions domain yet.
    }
}

@Composable
private fun trainingsSubtitle(state: HomeUiState): String {
    val names = state.trainings.opponentNames
    val who = when (names.size) {
        1 -> stringResource(Res.string.home_trainings_names, names[0])
        2 -> stringResource(Res.string.home_trainings_pair, names[0], names[1])
        else -> stringResource(Res.string.home_trainings_many, names.size)
    }
    val count = state.trainings.inProgress
    val progress = when (count) {
        0 -> stringResource(Res.string.home_in_progress_none)
        1 -> stringResource(Res.string.home_in_progress_one)
        else -> stringResource(Res.string.home_in_progress_many, count)
    }
    return "$who · $progress"
}

@Composable
private fun reviewSubtitle(last: LastGame): String {
    val outcome = stringResource(
        when (last.outcome) {
            LastGameOutcome.Win -> Res.string.home_outcome_win
            LastGameOutcome.Draw -> Res.string.home_outcome_draw
            LastGameOutcome.Loss -> Res.string.home_outcome_loss
        },
    )
    val rival = last.opponentName
    return when {
        rival != null && last.moves == 1 -> stringResource(Res.string.home_review_last_vs_one, outcome, rival)
        rival != null -> stringResource(Res.string.home_review_last_vs, outcome, rival, last.moves)
        last.moves == 1 -> stringResource(Res.string.home_review_last_one, outcome)
        else -> stringResource(Res.string.home_review_last, outcome, last.moves)
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: (() -> Unit)?) {
    val colors = ChessTier.colors
    Column {
        Row(
            Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
                .padding(vertical = 16.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = ChessTier.type.action.copy(fontSize = 20.sp, color = colors.ink))
                Text(subtitle, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp, color = colors.support))
            }
            if (onClick != null) LineIcon(LineIconKind.Next, colors.ink, size = 20.dp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

private fun neighborhood(id: String): StringResource = OpponentTexts.neighborhood.getValue(id)
private fun subject(id: String): StringResource = OpponentTexts.subject.getValue(id)
