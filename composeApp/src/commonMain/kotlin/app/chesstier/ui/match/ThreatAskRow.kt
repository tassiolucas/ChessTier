package app.chesstier.ui.match

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.chesstier.resources.Res
import app.chesstier.resources.match_threat_ask
import app.chesstier.resources.match_threat_nothing
import androidx.compose.ui.unit.dp
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

/** #62: the coach button "O que ele ameaça?"; once asked, "Nada" answers that no piece is under threat. */
@Composable
fun ThreatAskRow(asking: Boolean, onAsk: () -> Unit, onNothing: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChessButton(stringResource(Res.string.match_threat_ask), ButtonKind.Secondary, onAsk, Modifier.weight(1f), horizontalPadding = 12.dp)
        if (asking) ChessButton(stringResource(Res.string.match_threat_nothing), ButtonKind.Primary, onNothing, horizontalPadding = 16.dp)
    }
}
