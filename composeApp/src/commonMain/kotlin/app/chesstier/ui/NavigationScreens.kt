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
import app.chesstier.resources.Res
import app.chesstier.resources.nav_back
import org.jetbrains.compose.resources.stringResource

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
