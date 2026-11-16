package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.home.HomeUiState
import app.chesstier.insight.Concept
import app.chesstier.puzzle.ThemeReview
import app.chesstier.resources.*
import app.chesstier.ui.home.reviewSubtitle
import org.jetbrains.compose.resources.stringResource

/** Short theme name of a puzzle concept; the badge catalog's gerund labels do not fit a list row. */
@Composable
fun themeName(concept: Concept): String {
    val name = when (concept) {
        Concept.CAPTURES_HANGING -> Res.string.theme_hanging
        Concept.FORK -> Res.string.theme_fork
        Concept.PIN -> Res.string.theme_pin
        Concept.SKEWER -> Res.string.theme_skewer
        Concept.CHECKMATE -> Res.string.theme_mate
        else -> return app.chesstier.badge.ConceptCatalog.badgeLabel(concept)
    }
    return stringResource(name)
}

/** "Jogo livre" tab (7a): free match, puzzle themes met in the lessons with their reviews, and game review. */
@Composable
fun FreePlayScreen(
    facade: TrainingFacade,
    onFreeMatch: () -> Unit,
    onReview: (Concept?) -> Unit,
    onReviewGames: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val games by facade.recentGames.collectAsState()
    val lessons by facade.tutorLessons.collectAsState()
    val training by facade.puzzleTraining.collectAsState()
    // Recomputed whenever lessons or the review queue change.
    val themes = remember(lessons, training) { facade.reviewThemes() }
    val last = games.firstOrNull()
    FreePlayContent(
        themes = themes,
        lastElo = last?.engineElo,
        lastGame = last?.let { HomeUiState.lastGameOf(it) },
        onFreeMatch = onFreeMatch,
        onReview = onReview,
        onReviewGames = onReviewGames,
        modifier = modifier,
    )
}

@Composable
fun FreePlayContent(
    themes: List<ThemeReview>,
    lastElo: Int?,
    lastGame: app.chesstier.home.LastGame?,
    onFreeMatch: () -> Unit,
    onReview: (Concept?) -> Unit,
    onReviewGames: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessTier.colors
    val total = themes.sumOf { it.due.size }
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.free_play_plate), style = ChessTier.type.plate.copy(color = colors.support))
        Text(stringResource(Res.string.free_play_title), style = ChessTier.type.speech.copy(fontSize = 36.sp, lineHeight = 44.sp, color = colors.ink))
        Text(stringResource(Res.string.free_play_subtitle), style = ChessTier.type.speech.copy(fontSize = 16.sp, color = colors.support))
        InkCard(onFreeMatch) {
            Text(stringResource(Res.string.free_play_match_title), style = ChessTier.type.speech.copy(fontSize = 26.sp, color = colors.ink))
            Text(stringResource(Res.string.free_play_match_text), style = ChessTier.type.speech.copy(fontSize = 15.sp, lineHeight = 21.sp, color = colors.support))
            if (lastElo != null) Text(stringResource(Res.string.free_play_match_last, lastElo), style = ChessTier.type.plate.copy(color = colors.ink))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.free_play_puzzles_title), Modifier.weight(1f), style = ChessTier.type.plate.copy(color = colors.support))
            if (total > 0) Text(stringResource(Res.string.free_play_due_total, total), style = ChessTier.type.action.copy(fontSize = 14.sp, color = colors.support))
        }
        Text(stringResource(Res.string.free_play_puzzles_hint), style = ChessTier.type.speech.copy(fontSize = 15.sp, color = colors.support))
        if (themes.isEmpty()) Text(stringResource(Res.string.free_play_puzzles_empty), style = ChessTier.type.speech.copy(fontSize = 15.sp, color = colors.ink))
        themes.forEach { ThemeRow(it, onReview) }
        if (total > 0) {
            val label = if (total == 1) stringResource(Res.string.free_play_review_all_one) else stringResource(Res.string.free_play_review_all, total)
            Text(
                label,
                Modifier.fillMaxWidth().padding(top = 4.dp).background(colors.ink).heightIn(min = 56.dp)
                    .clickable(role = Role.Button) { onReview(null) }.padding(16.dp),
                style = ChessTier.type.action.copy(fontSize = 17.sp, color = colors.background),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        InkCard(if (lastGame != null) onReviewGames else null, Modifier.padding(top = 8.dp)) {
            Text(stringResource(Res.string.home_review_title), style = ChessTier.type.action.copy(fontSize = 20.sp, color = colors.ink))
            Text(
                lastGame?.let { reviewSubtitle(it) } ?: stringResource(Res.string.home_review_none),
                style = ChessTier.type.speech.copy(fontSize = 15.sp, color = colors.support),
            )
        }
    }
}

@Composable
private fun ThemeRow(theme: ThemeReview, onReview: (Concept?) -> Unit) {
    val colors = ChessTier.colors
    val due = theme.due.size
    InkCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(themeName(theme.concept), style = ChessTier.type.action.copy(fontSize = 18.sp, color = colors.ink))
                Text(
                    if (due > 0) stringResource(Res.string.free_play_theme_due, due) else stringResource(Res.string.free_play_theme_done),
                    style = ChessTier.type.speech.copy(fontSize = 14.sp, color = colors.support),
                )
            }
            if (due > 0) {
                Text(
                    stringResource(Res.string.free_play_review),
                    Modifier.hairline(colors.ink).heightIn(min = 48.dp).clickable(role = Role.Button) { onReview(theme.concept) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    style = ChessTier.type.action.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.ink),
                )
            } else {
                Text(stringResource(Res.string.free_play_up_to_date), style = ChessTier.type.action.copy(fontSize = 14.sp, color = colors.support))
            }
        }
    }
}

/** Paper card with the hairline border of the design; clickable when [onClick] is set. */
@Composable
private fun InkCard(onClick: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = ChessTier.colors
    Column(
        modifier.fillMaxWidth().background(colors.bubble).hairline(colors.ink)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}
