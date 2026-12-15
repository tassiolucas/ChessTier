package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import platform.UIKit.UIPasteboard

/**
 * AC-REL-14: tela simples da abertura seguinte a um crash. Texto fixo (sem composeResources: se o crash foi justamente
 * de recursos, a tela ainda abre), rolável, com Copiar (área de transferência) e Continuar (apaga o arquivo e segue).
 */
@Composable
fun PreviousCrashScreen(report: String, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("O app fechou na última vez")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(report, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { UIPasteboard.generalPasteboard.string = report }) { Text("Copiar") }
            Button(onClick = onContinue) { Text("Continuar") }
        }
    }
}
