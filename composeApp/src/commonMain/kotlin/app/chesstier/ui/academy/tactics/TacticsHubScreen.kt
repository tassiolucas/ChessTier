package app.chesstier.ui.academy.tactics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.academy.tactics.TacticsGroup
import app.chesstier.academy.TutorBands
import app.chesstier.academy.eloSpanText
import app.chesstier.academy.tutorBandLabel
import app.chesstier.academy.tactics.TacticsTheme
import app.chesstier.resources.*
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.kit.DsButton
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource

/** Looks a Lichess theme text up by key (`name` or `def`); falls back to the key so a missing string never crashes. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun tacticsThemeText(key: String, part: String): String =
    Res.allStringResources["academy_tactics_theme_${key}_$part"]?.let { stringResource(it) } ?: key

/** Short counter for a theme card ("3 resolvidos"); null while nothing is solved so the card keeps its layout. */
@Composable
fun tacticsSolvedText(solved: Int): String? = when {
    solved <= 0 -> null
    solved == 1 -> stringResource(Res.string.academy_tactics_solved_one, solved)
    else -> stringResource(Res.string.academy_tactics_solved_many, solved)
}

/** Hub 6b Táticas card line: themes with at least one solved puzzle ("n de 36 temas"). */
@Composable
fun tacticsThemesStartedText(progress: app.chesstier.academy.tactics.ThemeProgress): String =
    stringResource(Res.string.academy_tactics_themes_started, progress.started, progress.total)

/** Stateless 6e screen: the level card, the group filter, the theme grid and the Woodpecker card. */
@Composable
fun TacticsHubContent(
    rating: Int,
    group: TacticsGroup,
    cycleLabel: String,
    solvedByTheme: Map<String, Int> = emptyMap(),
    onGroup: (TacticsGroup) -> Unit,
    onDaily: () -> Unit,
    onTheme: (String) -> Unit,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier,
    onRush: (() -> Unit)? = null,
) {
    val band = TutorBands.forElo(rating)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.academy_tactics_topbar), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
        TacticsHubTitle()
        Frame(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.academy_tactics_your_level), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
                    Text(rating.toString(), style = ChessTier.type.speech.copy(fontSize = 34.sp, color = ChessTier.colors.ink))
                    // Own line: beside the rating it was squeezed by the button at font 1.3 and broke "1400–1600" (AC-ACA-12).
                    Text(tutorBandLabel(band), style = ChessTier.type.action.copy(fontSize = 12.sp, color = ChessTier.colors.ink))
                }
                DsButton(stringResource(Res.string.academy_tactics_daily), onDaily, primary = true)
            }
        }
        GroupFilter(group, onGroup)
        Text(
            when (group) {
                TacticsGroup.MOTIVES -> stringResource(Res.string.academy_tactics_section_motives)
                TacticsGroup.MATES -> stringResource(Res.string.academy_tactics_section_mates)
                TacticsGroup.PHASE -> stringResource(Res.string.academy_tactics_section_phase)
            },
            style = ChessTier.type.plate.copy(color = ChessTier.colors.support),
        )
        TacticsCatalog.inGroup(group).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { ThemeCard(it, solvedByTheme[it.key] ?: 0, { onTheme(it.key) }, Modifier.weight(1f)) }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
        WideCard(stringResource(Res.string.academy_tactics_cycle_title), stringResource(Res.string.academy_tactics_cycle_body), onCycle, extra = cycleLabel)
        // AC-TRE-33: a Corrida de puzzles tem entrada em Academia > Táticas: o mesmo cartão largo do Ciclo, com título, fala e a seta.
        if (onRush != null) WideCard(stringResource(Res.string.academy_rush_title), stringResource(Res.string.academy_rush_card_body), onRush, Modifier.testTag(RUSH_ENTRY_TAG), chevron = true)
    }
}

/** Wide card of 6e (Ciclo): title and line; [extra] is the accent line under them, [chevron] the arrow of an entry that opens a screen. */
@Composable
private fun WideCard(title: String, body: String, onClick: () -> Unit, modifier: Modifier = Modifier, extra: String? = null, chevron: Boolean = false) {
    Frame(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = ChessTier.type.speech.copy(color = ChessTier.colors.ink, fontSize = 20.sp))
                Text(body, style = ChessTier.type.speech.copy(color = ChessTier.colors.support, fontSize = 14.sp, lineHeight = 19.sp))
                if (extra != null) Text(extra, style = ChessTier.type.action.copy(color = ChessTier.colors.accent, fontSize = 13.sp))
            }
            if (chevron) LineIcon(LineIconKind.Next, ChessTier.colors.ink, size = 20.dp, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

/** The "Táticas" heading of 6e. */
@Composable
fun TacticsHubTitle() {
    Text(stringResource(Res.string.academy_tactics_title), style = ChessTier.type.characterName.copy(fontSize = 40.sp, color = ChessTier.colors.ink))
}

@Composable
private fun GroupFilter(selected: TacticsGroup, onSelect: (TacticsGroup) -> Unit) {
    Row(Modifier.fillMaxWidth().border(2.dp, ChessTier.colors.ink)) {
        TacticsGroup.entries.forEach { g ->
            val on = g == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .background(if (on) ChessTier.colors.ink else ChessTier.colors.bubble)
                    .clickable(role = Role.Tab, onClick = { onSelect(g) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when (g) {
                        TacticsGroup.MOTIVES -> stringResource(Res.string.academy_tactics_group_motives)
                        TacticsGroup.MATES -> stringResource(Res.string.academy_tactics_group_mates)
                        TacticsGroup.PHASE -> stringResource(Res.string.academy_tactics_group_phase)
                    },
                    style = ChessTier.type.action.copy(color = if (on) ChessTier.colors.bubble else ChessTier.colors.ink),
                )
            }
        }
    }
}

/** Test tag of the Corrida de puzzles shortcut of the hub. */
const val RUSH_ENTRY_TAG = "tactics-rush-entry"

/** Test tag of the row of level squares of a theme card. */
const val LEVEL_SQUARES_TAG = "tactics-level-squares"

@Composable
private fun ThemeCard(theme: TacticsTheme, solved: Int, onClick: () -> Unit, modifier: Modifier) {
    Frame(modifier.clickable(role = Role.Button, onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(12.dp).heightIn(min = 56.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tacticsThemeText(theme.key, "name"), style = ChessTier.type.action.copy(color = ChessTier.colors.ink, fontSize = 15.sp))
            // AC-LAY-07 / #735: the Elo text and the level squares do not fit side by side in a half-width card at font 1.3:
            // the squares go on their own line, so nothing touches or is cut.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    eloSpanText(TutorBands.eloSpan(theme.levels)),
                    style = ChessTier.type.plate.copy(color = ChessTier.colors.ink, fontSize = 11.sp),
                )
                Row(Modifier.testTag(LEVEL_SQUARES_TAG), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    (1..4).forEach { n ->
                        Box(
                            Modifier.size(10.dp).border(1.5.dp, ChessTier.colors.ink)
                                .background(if (n in theme.levels) ChessTier.colors.ink else ChessTier.colors.bubble),
                        )
                    }
                }
            }
            tacticsSolvedText(solved)?.let {
                Text(it, style = ChessTier.type.plate.copy(color = ChessTier.colors.accent, fontSize = 11.sp))
            }
        }
    }
}

/** Square paper frame with the offset shadow of the Academy boards. */
@Composable
private fun Frame(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.padding(end = 4.dp, bottom = 4.dp)) {
        Box(Modifier.matchParentSize().offset(4.dp, 4.dp).background(ChessTier.colors.ink))
        Box(Modifier.background(ChessTier.colors.bubble).border(2.dp, ChessTier.colors.ink)) { content() }
    }
}

/** Stateful 6e: reads the saved tactics progress and asks [onPlay] for `theme:<key>`, `daily` or `cycle`. */
@Composable
fun TacticsHubScreen(facade: app.chesstier.TrainingFacade, onPlay: (String) -> Unit) {
    val state = androidx.compose.runtime.remember { facade.tacticsStore.load() }
    var group by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(TacticsGroup.MOTIVES) }
    val progress = state.woodpecker
    val cycleLabel = progress.targetSeconds?.let { stringResource(Res.string.academy_tactics_cycle_next, progress.nextCycle, clockText(it)) }
        ?: stringResource(Res.string.academy_tactics_cycle_first)
    TacticsHubContent(
        rating = state.ratingFor(facade.tankElo()).rating.toInt(),
        group = group,
        cycleLabel = cycleLabel,
        solvedByTheme = TacticsCatalog.themes.associate { it.key to state.solvedIn(it.key) },
        onGroup = { group = it },
        onDaily = { onPlay("daily") },
        onTheme = { onPlay("theme:$it") },
        onCycle = { onPlay("cycle") },
        onRush = { onPlay("rush") },
    )
}
