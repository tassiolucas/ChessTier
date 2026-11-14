package app.chesstier.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.LESSONS_PER_FLOOR
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.badges_count
import app.chesstier.resources.badges_earned
import app.chesstier.resources.badges_elo_range
import app.chesstier.resources.badges_floor
import app.chesstier.resources.badges_pending
import app.chesstier.resources.badges_title
import app.chesstier.resources.tabs_provisional
import app.chesstier.resources.trainings_action_continue
import app.chesstier.resources.trainings_action_replay
import app.chesstier.resources.trainings_action_start
import app.chesstier.resources.trainings_lessons_count
import app.chesstier.resources.trainings_title
import app.chesstier.tabs.BadgeRow
import app.chesstier.tabs.BadgesTabUiState
import app.chesstier.tabs.TrainingRow
import app.chesstier.tabs.TrainingStatus
import app.chesstier.tabs.TrainingsTabUiState
import app.chesstier.ui.badge.BadgeEarnedTexts
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import org.jetbrains.compose.resources.stringResource

/** Treinos tab (provisional look, reusing approved cards): unlocked characters; a tap opens their lessons. */
@Composable
fun TrainingsTab(journey: JourneyProgress, onOpen: (opponentId: String) -> Unit) {
    val state = TrainingsTabUiState.from(journey)
    TabList(stringResource(Res.string.trainings_title)) {
        items(state.rows, key = { it.opponent.id }) { row -> TrainingCard(row) { onOpen(row.opponent.id) } }
    }
}

/** Insígnias tab (provisional look): the 12 insignias, earned filled and the others outlined. */
@Composable
fun BadgesTab(journey: JourneyProgress) {
    val state = BadgesTabUiState.from(journey)
    val night = ChessTier.colors === NightColors
    TabList(stringResource(Res.string.badges_title), stringResource(Res.string.badges_count, state.earnedCount, Roster.FLOORS)) {
        items(state.badges, key = { it.opponent.id }) { row -> BadgeCard(row, night) }
    }
}

@Composable
private fun TabList(title: String, subtitle: String? = null, rows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Column(Modifier.padding(top = 20.dp)) { ScreenTitle(title, subtitle) } }
        rows()
        item {
            Text(
                stringResource(Res.string.tabs_provisional),
                style = ChessTier.type.speech.copy(color = ChessTier.colors.support),
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun TrainingCard(row: TrainingRow, onClick: () -> Unit) {
    val action = when (row.status) {
        TrainingStatus.NotStarted -> Res.string.trainings_action_start
        TrainingStatus.InProgress -> Res.string.trainings_action_continue
        TrainingStatus.Done -> Res.string.trainings_action_replay
    }
    PaperCard(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.opponent.name, style = ChessTier.type.plate.copy(color = ChessTier.colors.ink))
                Text(
                    stringResource(Res.string.trainings_lessons_count, row.lessonsDone, LESSONS_PER_FLOOR),
                    style = ChessTier.type.speech.copy(color = ChessTier.colors.support),
                )
            }
            Tag(stringResource(action))
        }
    }
}

@Composable
private fun BadgeCard(row: BadgeRow, night: Boolean) {
    val opponent = row.opponent
    val state = if (row.earned) {
        BadgeState.Earned(Color(OpponentBoards.forOpponent(opponent).skin.colors(night).dark))
    } else BadgeState.Locked
    PaperCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(state, size = 48.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(BadgeEarnedTexts.insigniaName(opponent.id)),
                    style = ChessTier.type.plate.copy(color = ChessTier.colors.ink),
                )
                Text(
                    stringResource(Res.string.badges_floor, opponent.floor) + " · " +
                        stringResource(Res.string.badges_elo_range, opponent.eloMin, opponent.eloMax),
                    style = ChessTier.type.speech.copy(color = ChessTier.colors.support),
                )
                Text(
                    stringResource(if (row.earned) Res.string.badges_earned else Res.string.badges_pending),
                    style = ChessTier.type.action.copy(color = ChessTier.colors.ink),
                )
            }
        }
    }
}
