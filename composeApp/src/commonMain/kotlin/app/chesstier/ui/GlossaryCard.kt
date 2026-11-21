package app.chesstier.ui

import app.chesstier.ui.kit.DsButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.glossary.GlossaryEntry

/**
 * Cartão do glossário (um [PaperDialog]): definição curta do termo e atalho para a aula.
 * [onOpenLesson] recebe o id da aula relacionada; o botão só aparece quando há aula.
 */
@Composable
fun GlossaryCard(
    entry: GlossaryEntry,
    onDismiss: () -> Unit,
    onOpenLesson: (lessonId: String) -> Unit,
) {
    PaperDialog(title = entry.title, onDismiss = onDismiss) {
        Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Box(Modifier.width(80.dp).height(2.dp).background(ChessTier.colors.accent))
        }
        Text(entry.definition, style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DsButton("Fechar", onDismiss, Modifier.weight(1f))
            if (entry.lessonId.isNotEmpty()) {
                DsButton("Ver lição", { onOpenLesson(entry.lessonId) }, Modifier.weight(1f), primary = true)
            }
        }
    }
}
