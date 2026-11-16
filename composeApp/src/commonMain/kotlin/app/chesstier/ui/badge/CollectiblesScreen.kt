package app.chesstier.ui.badge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.badge.collectibles
import app.chesstier.journey.JourneyProgress
import app.chesstier.resources.Res
import app.chesstier.resources.collectibles_count
import app.chesstier.resources.collectibles_locked
import app.chesstier.resources.collectibles_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import org.jetbrains.compose.resources.stringResource

private const val PER_ROW = 3

/** Colecionáveis tab: the 12 insignias, earned ones filled (with the real art when it exists), the rest dashed. */
@Composable
fun CollectiblesScreen(journey: JourneyProgress, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val items = collectibles(journey)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.collectibles_title), style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
        Text(
            stringResource(Res.string.collectibles_count, items.count { it.earned }, items.size),
            style = ChessTier.type.plate, color = colors.support,
        )
        items.chunked(PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { item ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val state = if (item.earned) BadgeState.Earned(colors.accent, InsigniaImages.small(item.opponentId)) else BadgeState.Locked
                        Badge(state, size = 72.dp)
                        val label = if (item.earned) stringResource(BadgeEarnedTexts.insigniaName(item.opponentId)) else stringResource(Res.string.collectibles_locked)
                        Text(label, style = ChessTier.type.plate.copy(fontSize = 11.sp), color = if (item.earned) colors.ink else colors.support)
                    }
                }
            }
        }
    }
}
