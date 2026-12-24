package app.chesstier.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind

/**
 * Linha de lista do design system (Início, ficha 6d): título de ação, fala de apoio, seta e fio de 1 dp embaixo.
 * [trailing] vai antes da seta; [divider] = false tira o fio da última linha de um cartão.
 */
@Composable
fun LinkRow(
    title: String, subtitle: String, onClick: (() -> Unit)?, modifier: Modifier = Modifier,
    divider: Boolean = true, trailing: (@Composable () -> Unit)? = null,
) {
    val colors = ChessTier.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
                .padding(vertical = 16.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = ChessTier.type.action.copy(fontSize = 20.sp, color = colors.ink))
                Text(subtitle, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp, color = colors.support))
            }
            if (trailing != null) Box(Modifier.padding(horizontal = 12.dp)) { trailing() }
            if (onClick != null) LineIcon(LineIconKind.Next, colors.ink, size = 20.dp)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}
