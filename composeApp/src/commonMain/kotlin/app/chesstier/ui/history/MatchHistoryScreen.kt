package app.chesstier.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.history.MatchDay
import app.chesstier.history.MatchEntry
import app.chesstier.history.MatchFilter
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchHistoryState
import app.chesstier.history.MatchKind
import app.chesstier.history.MatchOutcome
import app.chesstier.history.MatchStats
import app.chesstier.resources.*
import app.chesstier.ui.ChessTier
import app.chesstier.ui.FullScreenFrame
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.bad
import app.chesstier.ui.flatShadow
import app.chesstier.ui.good
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.MIN_TOUCH_TARGET
import app.chesstier.ui.rememberAppInForeground
import org.jetbrains.compose.resources.stringResource

/**
 * Histórico de partidas (AC-PAR-06): reads the saved games from the facade, derives [MatchHistoryState] and delegates the drawing
 * to [MatchHistoryContent]. "Hoje" follows the device clock and is read again when the app comes back to the foreground.
 */
@Composable
fun MatchHistoryScreen(facade: TrainingFacade, onBack: () -> Unit, onOpen: (String) -> Unit, onPlay: () -> Unit) {
    val games by facade.recentGames.collectAsState()
    var filter by rememberSaveable { mutableStateOf(MatchFilter.ALL) }
    val foreground = rememberAppInForeground()
    var today by remember { mutableStateOf(facade.engagement.today()) }
    LaunchedEffect(foreground) { if (foreground) today = facade.engagement.today() }
    val state = remember(games, filter, today) { MatchHistory.of(games, filter, today, facade.dayOffset) }
    FullScreenFrame(onBack) { MatchHistoryContent(state, onFilter = { filter = it }, onOpen = onOpen, onPlay = onPlay) }
}

@Composable
fun MatchHistoryContent(state: MatchHistoryState, onFilter: (MatchFilter) -> Unit, onOpen: (String) -> Unit, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 20.dp).testTag("match-history"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.history_eyebrow), style = ChessTier.type.plate.copy(color = colors.support))
            Text(stringResource(Res.string.history_title), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 38.sp, lineHeight = 42.sp))
        }
        if (state.neverPlayed) {
            EmptyHistory(onPlay)
            return@Column
        }
        StatsCard(state.stats)
        FilterChips(state, onFilter)
        if (state.filteredOut) {
            Text(stringResource(Res.string.history_filtered_out), style = ChessTier.type.speech.copy(color = colors.support), modifier = Modifier.testTag("history-filtered-out"))
        }
        state.groups.forEach { group ->
            Column {
                Text(dayLabel(group.day), style = ChessTier.type.plate.copy(color = colors.support), modifier = Modifier.padding(bottom = 6.dp))
                Box(Modifier.fillMaxWidth().height(HAIRLINE_WIDTH).background(colors.ink))
                group.entries.forEach { entry -> MatchRow(entry) { onOpen(entry.id) } }
            }
        }
    }
}

@Composable
private fun EmptyHistory(onPlay: () -> Unit) {
    val colors = ChessTier.colors
    Column(Modifier.fillMaxWidth().background(colors.bubble).hairline(colors.ink).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.history_empty_title), style = ChessTier.type.action.copy(color = colors.ink, fontSize = 20.sp))
        Text(stringResource(Res.string.history_empty_body), style = ChessTier.type.speech.copy(color = colors.support))
        DsButton(stringResource(Res.string.history_empty_cta), onPlay, Modifier.fillMaxWidth().testTag("history-empty-play"), primary = true)
    }
}

/** Header numbers: games, score, the win/draw/loss bar and the win streak with the record to beat. */
@Composable
private fun StatsCard(stats: MatchStats) {
    val colors = ChessTier.colors
    Column(
        Modifier.fillMaxWidth().flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.ink).padding(14.dp).testTag("history-stats"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (stats.total == 1) stringResource(Res.string.history_stats_games_one) else stringResource(Res.string.history_stats_games_many, stats.total),
                style = ChessTier.type.plate.copy(color = colors.ink),
            )
            Text(stringResource(Res.string.history_stats_score, stats.scorePercent), style = ChessTier.type.plate.copy(color = colors.ink))
        }
        OutcomeBar(stats)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // One game reads in the singular ("1 Empate"), the same word of its row.
            StatCell(stats.wins, stringResource(if (stats.wins == 1) Res.string.history_outcome_win else Res.string.history_stats_wins), colors.good, Modifier.weight(1f))
            StatCell(stats.draws, stringResource(if (stats.draws == 1) Res.string.history_outcome_draw else Res.string.history_stats_draws), colors.support, Modifier.weight(1f))
            StatCell(stats.losses, stringResource(if (stats.losses == 1) Res.string.history_outcome_loss else Res.string.history_stats_losses), colors.bad, Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Text(streakLine(stats), style = ChessTier.type.speech.copy(color = if (stats.onRecordStreak) colors.accent else colors.ink, fontSize = 16.sp, lineHeight = 22.sp), modifier = Modifier.testTag("history-streak"))
    }
}

@Composable
private fun streakLine(stats: MatchStats): String {
    val now = when (stats.winStreak) {
        0 -> stringResource(Res.string.history_streak_none)
        1 -> stringResource(Res.string.history_streak_one)
        else -> stringResource(Res.string.history_streak_many, stats.winStreak)
    }
    val tail = when {
        stats.onRecordStreak -> stringResource(Res.string.history_streak_record)
        stats.bestWinStreak >= 2 -> stringResource(Res.string.history_streak_best, stats.bestWinStreak)
        else -> return now
    }
    return "$now $tail"
}

/** One bar split by result, in the order wins, draws, losses; an empty share takes no room. */
@Composable
private fun OutcomeBar(stats: MatchStats) {
    val colors = ChessTier.colors
    val description = stringResource(Res.string.history_stats_bar_a11y, stats.wins, stats.draws, stats.losses)
    Row(Modifier.fillMaxWidth().height(14.dp).hairline(colors.ink, 1.dp).semantics { contentDescription = description }) {
        if (stats.wins > 0) Box(Modifier.weight(stats.wins.toFloat()).fillMaxHeight().background(colors.good))
        if (stats.draws > 0) Box(Modifier.weight(stats.draws.toFloat()).fillMaxHeight().background(colors.support))
        if (stats.losses > 0) Box(Modifier.weight(stats.losses.toFloat()).fillMaxHeight().background(colors.bad))
    }
}

@Composable
private fun StatCell(count: Int, label: String, dot: Color, modifier: Modifier) {
    val colors = ChessTier.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(10.dp).background(dot))
            Text(count.toString(), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 26.sp, lineHeight = 30.sp))
        }
        Text(label, style = ChessTier.type.speech.copy(color = colors.support, fontSize = 14.sp, lineHeight = 18.sp))
    }
}

@Composable
private fun FilterChips(state: MatchHistoryState, onFilter: (MatchFilter) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MatchFilter.entries.forEach { filter ->
            FilterChip(stringResource(Res.string.history_filter_chip, filterName(filter), state.stats.count(filter)), filter == state.filter, filter) { onFilter(filter) }
        }
    }
}

@Composable
private fun filterName(filter: MatchFilter): String = stringResource(
    when (filter) {
        MatchFilter.ALL -> Res.string.history_filter_all
        MatchFilter.WINS -> Res.string.history_filter_wins
        MatchFilter.DRAWS -> Res.string.history_filter_draws
        MatchFilter.LOSSES -> Res.string.history_filter_losses
    },
)

@Composable
private fun FilterChip(label: String, selected: Boolean, filter: MatchFilter, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Box(
        Modifier.defaultMinSize(minWidth = MIN_TOUCH_TARGET, minHeight = MIN_TOUCH_TARGET)
            .background(if (selected) colors.ink else colors.bubble).hairline(colors.ink)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp).testTag("history-filter-${filter.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ChessTier.type.action.copy(color = if (selected) colors.background else colors.ink, fontSize = 15.sp), softWrap = false)
    }
}

/** A finished game: the result square, who it was against, and how it went. The whole row opens the game. */
@Composable
private fun MatchRow(entry: MatchEntry, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Column {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = MIN_TOUCH_TARGET)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp, horizontal = 4.dp).testTag("history-row-${entry.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutcomeSquare(entry.outcome)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(matchTitle(entry), style = ChessTier.type.action.copy(fontSize = 18.sp, color = colors.ink))
                Text(matchDetail(entry), style = ChessTier.type.speech.copy(fontSize = 15.sp, lineHeight = 20.sp, color = colors.support))
            }
            LineIcon(LineIconKind.Next, colors.ink, size = 20.dp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

/** The result as a coloured square with its letter; read aloud as the whole word. */
@Composable
internal fun OutcomeSquare(outcome: MatchOutcome, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val (fill, letter) = when (outcome) {
        MatchOutcome.WIN -> colors.good to Res.string.history_outcome_win_letter
        MatchOutcome.DRAW -> colors.support to Res.string.history_outcome_draw_letter
        MatchOutcome.LOSS -> colors.bad to Res.string.history_outcome_loss_letter
    }
    val name = outcomeName(outcome)
    Box(modifier.size(40.dp).background(fill).clearAndSetSemantics { contentDescription = name }, contentAlignment = Alignment.Center) {
        Text(stringResource(letter), style = ChessTier.type.action.copy(color = colors.bubble, fontSize = 20.sp))
    }
}

@Composable
internal fun outcomeName(outcome: MatchOutcome): String = stringResource(
    when (outcome) {
        MatchOutcome.WIN -> Res.string.history_outcome_win
        MatchOutcome.DRAW -> Res.string.history_outcome_draw
        MatchOutcome.LOSS -> Res.string.history_outcome_loss
    },
)

/** Who the game was against, by kind: "Desafio da Sarah", "Lição 13 · Sarah", "Jogo livre · motor 1200". */
@Composable
internal fun matchTitle(entry: MatchEntry): String {
    val tutor = entry.opponent
    return when (entry.kind) {
        MatchKind.FREE -> if (tutor != null) stringResource(Res.string.history_title_free_tutor, tutor.name) else stringResource(Res.string.history_title_free_engine, entry.engineElo)
        MatchKind.CHALLENGE -> when {
            tutor == null -> stringResource(Res.string.history_title_engine, entry.engineElo)
            tutor.feminine -> stringResource(Res.string.history_title_challenge_f, tutor.name)
            else -> stringResource(Res.string.history_title_challenge_m, tutor.name)
        }
        MatchKind.LESSON, MatchKind.PROOF -> {
            val number = entry.lessonNumber
            when {
                tutor == null -> stringResource(Res.string.history_title_engine, entry.engineElo)
                number != null -> stringResource(Res.string.history_title_lesson, number, tutor.name)
                else -> stringResource(Res.string.history_title_lesson_plain, tutor.name)
            }
        }
        MatchKind.JOURNEY -> if (tutor != null) stringResource(Res.string.history_title_journey, tutor.name) else stringResource(Res.string.history_title_engine, entry.engineElo)
    }
}

/** "32 lances · xeque-mate · de brancas": what there is to say, in that order; a missing part leaves no gap. */
@Composable
internal fun matchDetail(entry: MatchEntry): String = listOfNotNull(
    if (entry.moves == 1) stringResource(Res.string.history_row_moves_one) else stringResource(Res.string.history_row_moves_many, entry.moves),
    entry.endReason,
    stringResource(if (entry.playedWhite) Res.string.history_row_white else Res.string.history_row_black),
).joinToString(" · ")

@Composable
private fun dayLabel(day: MatchDay): String = when (day) {
    MatchDay.Today -> stringResource(Res.string.history_day_today)
    MatchDay.Yesterday -> stringResource(Res.string.history_day_yesterday)
    MatchDay.Unknown -> stringResource(Res.string.history_day_unknown)
    is MatchDay.OnDate -> dateText(day)
}

/** "19/12", or "19/12/2025" for another year: day first, as dates are written in pt-BR. */
internal fun dateText(day: MatchDay.OnDate): String {
    fun two(n: Int) = n.toString().padStart(2, '0')
    val base = "${two(day.date.day)}/${two(day.date.month)}"
    return if (day.sameYear) base else "$base/${day.date.year}"
}
