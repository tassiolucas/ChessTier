package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Cores fixas de propósito: a tela abre quando o app caiu, talvez por causa do tema ou dos recursos. Sem MaterialTheme/Surface o
// Text usa conteúdo preto, que some sobre a janela preta do iOS em modo escuro (AC-REL-15).
private val Fundo = Color(0xFF14121C)
private val Texto = Color(0xFFF2F0F8)
private val Roxo = Color(0xFF6B54B0)

/**
 * AC-REL-14: tela simples da abertura seguinte a um crash. Texto fixo (sem composeResources: se o crash foi justamente
 * de recursos, a tela ainda abre), rolável, com Copiar ([onCopy] recebe o texto) e Continuar (apaga o arquivo e segue).
 * AC-REL-15: fundo e cores próprios, legíveis em modo claro e escuro.
 */
@Composable
fun PreviousCrashScreen(report: String, onCopy: (String) -> Unit, onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Fundo).safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("O app fechou na última vez", color = Texto, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(report, color = Texto, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { onCopy(report) },
                border = BorderStroke(1.dp, Texto),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Texto),
            ) { Text("Copiar") }
            Button(onClick = onContinue, colors = ButtonDefaults.buttonColors(containerColor = Roxo, contentColor = Color.White)) { Text("Continuar") }
        }
    }
}
