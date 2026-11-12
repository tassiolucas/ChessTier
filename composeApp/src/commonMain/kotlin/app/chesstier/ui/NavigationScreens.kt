package app.chesstier.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.navigation.Destination
import app.chesstier.resources.Res
import app.chesstier.resources.nav_back
import app.chesstier.resources.nav_placeholder_badges
import app.chesstier.resources.nav_placeholder_home
import app.chesstier.resources.nav_placeholder_map
import app.chesstier.resources.nav_placeholder_trainings
import app.chesstier.resources.nav_provisional_play
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

/**
 * Hub tab content. Início, Mapa, Treinos and Insígnias are placeholders until Redesigns 06, 07 and 13.
 * Início carries a provisional entry to the current match so it stays reachable.
 */
@Composable
fun TabPlaceholder(tab: Destination.Tab, onPlayMatch: () -> Unit) {
    val message = when (tab) {
        Destination.Home -> Res.string.nav_placeholder_home
        Destination.Map -> Res.string.nav_placeholder_map
        Destination.Trainings -> Res.string.nav_placeholder_trainings
        Destination.Badges -> Res.string.nav_placeholder_badges
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(message), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
        if (tab == Destination.Home) {
            Box(Modifier.padding(top = 24.dp)) {
                ChessButton(stringResource(Res.string.nav_provisional_play), ButtonKind.Primary, onPlayMatch)
            }
        }
    }
}

/** Frame of a full screen: back chevron on top, no bottom bar. */
@Composable
fun FullScreenFrame(onBack: () -> Unit, content: @Composable () -> Unit) {
    val backLabel = stringResource(Res.string.nav_back)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Box(
                Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = backLabel }
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { LineIcon(LineIconKind.Back, ChessTier.colors.ink, size = 24.dp) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}
