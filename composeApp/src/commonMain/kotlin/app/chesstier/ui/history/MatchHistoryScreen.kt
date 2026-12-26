package app.chesstier.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.academy.training.BodyText
import app.chesstier.academy.training.CellStrip
import app.chesstier.academy.training.StripCell
import app.chesstier.academy.training.Overline
import app.chesstier.academy.training.TrainingHeader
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
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.kit.LinkRow
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.SegmentedTabs
import app.chesstier.ui.rememberAppInForeground
import org.jetbrains.compose.resources.stringResource

/**
 * "Revisar partidas" (AC-PAR-06): reads the saved games from the facade, derives [MatchHistoryState] and delegates the drawing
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
    MatchHistoryContent(state, onFilter = { filter = it }, onOpen = onOpen, onPlay = onPlay, onBack = onBack)
}

/** Header of the Academy screens (6e): back arrow with the centered plate on one line, the title below. */
@Composable
internal fun ScreenTop(plate: String, title: String, onBack: () -> Unit, bottom: Dp = 12.dp) {
    Column {
        TrainingHeader(plate, onBack, stringResource(Res.string.nav_back))
        Text(title, Modifier.padding(top = 4.dp, bottom = bottom), style = ChessTier.type.characterName.copy(fontSize = 32.sp, color = ChessTier.colors.ink))
    }
}

@Composable
fun MatchHistoryContent(state: MatchHistoryState, onFilter: (MatchFilter) -> Unit, onOpen: (String) -> Unit, onPlay: () -> Unit, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("match-history")) {
        ScreenTop(stringResource(Res.string.history_eyebrow), stringResource(Res.string.history_title), onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.neverPlayed) {
                EmptyHistory(onPlay)
                return@Column
            }
            Numbers(state.stats)
            FilterTabs(state, onFilter)
            if (state.filteredOut) {
                BodyText(stringResource(Res.string.history_filtered_out), Modifier.testTag("history-filtered-out"), color = colors.support)
            }
            state.groups.forEach { group ->
                Column {
                    Overline(dayLabel(group.day), Modifier.padding(bottom = 6.dp))
                    Box(Modifier.fillMaxWidth().height(HAIRLINE_WIDTH).background(colors.ink))
                    group.entries.forEach { entry -> Box(Modifier.testTag("history-row-${entry.id}")) { LinkRow(matchTitle(entry), matchDetail(entry), { onOpen(entry.id) }) } }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistory(onPlay: () -> Unit) {
    BodyText(stringResource(Res.string.history_empty_body))
    DsButton(stringResource(Res.string.history_empty_cta), onPlay, Modifier.fillMaxWidth().testTag("history-empty-play"), primary = true)
}

/** The numbers of every game (6h cell strip), then the score and the win streak with the record to beat. */
@Composable
private fun Numbers(stats: MatchStats) {
    val colors = ChessTier.colors
    Column(Modifier.testTag("history-stats"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CellStrip(
            listOf(
                // One game reads in the singular ("1 Empate"), the same word of its row.
                StripCell(stats.wins.toString(), stringResource(if (stats.wins == 1) Res.string.history_outcome_win else Res.string.history_stats_wins)),
                StripCell(stats.draws.toString(), stringResource(if (stats.draws == 1) Res.string.history_outcome_draw else Res.string.history_stats_draws)),
                StripCell(stats.losses.toString(), stringResource(if (stats.losses == 1) Res.string.history_outcome_loss else Res.string.history_stats_losses)),
            ),
        )
        val games = if (stats.total == 1) stringResource(Res.string.history_stats_games_one) else stringResource(Res.string.history_stats_games_many, stats.total)
        BodyText("$games · ${stringResource(Res.string.history_stats_score, stats.scorePercent)}. ${streakLine(stats)}", Modifier.testTag("history-streak"), size = 16, color = colors.ink)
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

@Composable
private fun FilterTabs(state: MatchHistoryState, onFilter: (MatchFilter) -> Unit) {
    val filters = MatchFilter.entries
    SegmentedTabs(
        filters.map { filterName(it) }, filters.indexOf(state.filter), { onFilter(filters[it]) },
        tags = filters.map { "history-filter-${it.name.lowercase()}" }, size = 14.sp,
    )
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

/** "Vitória · 32 lances · xeque-mate · de brancas": what there is to say, in that order; a missing part leaves no gap. */
@Composable
internal fun matchDetail(entry: MatchEntry): String = listOfNotNull(
    outcomeName(entry.outcome),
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
