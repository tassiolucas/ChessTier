package app.chesstier.ui

import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import app.chesstier.resources.nav_placeholder_trainings
import org.jetbrains.compose.resources.stringResource

/**
 * Hub tab content. Treinos and Insígnias are placeholders until Redesigns 07 and 13;
 * Início, Aulas and Academia have their own screens and never reach here.
 */
@Composable
fun TabPlaceholder(tab: Destination.Tab) {
    val message = when (tab) {
        Destination.Home, Destination.LessonsMap -> return
        Destination.FreePlay -> Res.string.nav_placeholder_trainings
        Destination.Academy -> return
        Destination.Collectibles -> Res.string.nav_placeholder_badges
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(message), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
    }
}

/** Frame of a full screen: back chevron on top (on the left in landscape, so the board keeps the whole height, #570), no bottom bar. */
@Composable
fun FullScreenFrame(onBack: () -> Unit, content: @Composable () -> Unit) {
    val backLabel = stringResource(Res.string.nav_back)
    val back: @Composable () -> Unit = {
        Box(
            Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .semantics { contentDescription = backLabel }
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { LineIcon(LineIconKind.Back, ChessTier.colors.ink, size = 24.dp) }
    }
    // The two branches below are different trees: without this, turning the window (no Activity recreation) disposes the content
    // and recomposes it from scratch, dropping every remember/rememberSaveable under it (#619: the cycle went back to puzzle 1).
    val current by rememberUpdatedState(content)
    val kept = remember { movableContentOf { current() } }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.padding(horizontal = 4.dp)) { back() }
                Box(Modifier.weight(1f).fillMaxHeight()) { kept() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) { back() }
                Box(Modifier.weight(1f).fillMaxWidth()) { kept() }
            }
        }
    }
}
