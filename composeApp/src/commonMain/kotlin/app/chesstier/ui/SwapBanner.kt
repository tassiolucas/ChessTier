package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.resources.Res
import app.chesstier.resources.swap_banner_continue
import app.chesstier.resources.swap_banner_takeback
import app.chesstier.resources.swap_banner_text
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

/**
 * "Sit in my seat" (#64): shown while the player plays the opponent's side on the rotated board.
 * Exit: take the own move back, or continue (the opponent then plays the punishing move).
 */
@Composable
fun SwapBanner(onTakeback: () -> Unit, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.swap_banner_text), style = ChessTier.type.speech, color = ChessTier.colors.ink)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChessButton(stringResource(Res.string.swap_banner_takeback), ButtonKind.Secondary, onTakeback, Modifier.weight(1f), horizontalPadding = 8.dp)
            ChessButton(stringResource(Res.string.swap_banner_continue), ButtonKind.Primary, onContinue, Modifier.weight(1f), horizontalPadding = 8.dp)
        }
    }
}
