package app.chesstier.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.resources.Res
import app.chesstier.resources.academy_rush_best
import app.chesstier.resources.academy_rush_best_none
import app.chesstier.resources.academy_rush_card_body
import app.chesstier.resources.academy_rush_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.stringResource

const val RUSH_CARD_TAG = "rush-card"

/** Entrada da Corrida de puzzles (AC-TRE-33), na Início e em Academia > Táticas: título, regra em uma linha e o recorde. */
@Composable
fun RushCard(best: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Row(
        modifier.fillMaxWidth().testTag(RUSH_CARD_TAG).hairline(colors.ink).clickable(role = Role.Button, onClick = onClick).defaultMinSize(minHeight = 64.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(Res.string.academy_rush_title), style = ChessTier.type.speech.copy(fontSize = 20.sp, color = colors.ink))
            Text(stringResource(Res.string.academy_rush_card_body), style = ChessTier.type.speech.copy(fontSize = 14.sp, lineHeight = 19.sp, color = colors.support))
            Text(
                if (best > 0) stringResource(Res.string.academy_rush_best, best) else stringResource(Res.string.academy_rush_best_none),
                style = ChessTier.type.action.copy(fontSize = 13.sp, color = colors.accent),
            )
        }
    }
}
