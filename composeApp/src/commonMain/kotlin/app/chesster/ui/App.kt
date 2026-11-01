package app.chesster.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Slider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chesster.TrainingFacade
import app.chesster.board.BoardPhase
import app.chesster.coach.CoachPhase
import app.chesster.chess.detectStartingOrientation
import app.chesster.engine.OPPONENT_ELO_MAX
import app.chesster.engine.PLAYER_ELO_MAX
import app.chesster.engine.opponentFor
import app.chesster.game.PlayerColor
import kotlinx.coroutines.launch

expect fun createDefaultFacade(): TrainingFacade

@Composable
fun ChessTerApp(
    facade: TrainingFacade,
    onConnectBoard: (() -> Unit)? = null,
) {
    val profile by facade.profile.collectAsState()
    val coach by facade.coachText.collectAsState()
    val coachPhase by facade.coachPhase.collectAsState()
    val prompt by facade.prompt.collectAsState()
    val link by facade.link.collectAsState()
    val placement by facade.placement.collectAsState()
    val battery by facade.battery.collectAsState()
    val userColor by facade.userColor.collectAsState()
    val highlight by facade.highlight.collectAsState()
    val gameOrientation by facade.orientation.collectAsState()
    val orientation = gameOrientation ?: placement?.let(::detectStartingOrientation)
    var uci by remember { mutableStateOf("e2e4") }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    MaterialTheme(colorScheme = darkColorScheme()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ChessTer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            PlayerStrip(name = "Maia", badge = "M", badgeColor = Color(0xFF769656))
            ChessBoardView(
                placement = placement,
                userColor = userColor,
                orientation = orientation,
                highlight = highlight,
            )
            PlayerStrip(name = "Jogador", badge = "J", badgeColor = Color(0xFF8D8D8D))
            CoachBubble(phase = coachPhase, text = coach)
            Text(prompt)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch { facade.startGame(PlayerColor.WHITE) }
                }) { Text("Brancas") }
                Button(onClick = {
                    scope.launch { facade.startGame(PlayerColor.BLACK) }
                }) { Text("Pretas") }
            }

            if (facade.simulatorAvailable) {
                OutlinedTextField(
                    value = uci,
                    onValueChange = { uci = it },
                    label = { Text("Lance UCI (simulador)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = {
                    scope.launch {
                        runCatching { facade.simulateUci(uci) }
                    }
                }) { Text("Enviar lance") }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tabuleiro", style = MaterialTheme.typography.titleMedium)
                    Text(link.message)
                    link.deviceName?.let { Text(it) }
                    val charge = battery
                    if (charge != null) {
                        val charging = if (charge.charging) " · carregando" else ""
                        Text("Bateria ${charge.percent}%$charging")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val connect = onConnectBoard
                            if (connect != null) connect() else scope.launch { facade.connectBoard() }
                        }) { Text("Conectar tabuleiro") }
                        Button(onClick = {
                            scope.launch { facade.disconnectBoard() }
                        }) { Text("Desconectar") }
                    }
                    if (link.phase == BoardPhase.Error) {
                        Text("Feche o app oficial do Chessnut. Ele só aceita uma conexão.")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nível", style = MaterialTheme.typography.titleMedium)
                    EloSlider(
                        label = "Seu Elo",
                        value = profile.estimatedRating,
                        min = 0,
                        max = PLAYER_ELO_MAX,
                        onCommit = { scope.launch { facade.setPlayerElo(it) } },
                    )
                    EloSlider(
                        label = "Oponente",
                        value = profile.engineElo,
                        min = 0,
                        max = OPPONENT_ELO_MAX,
                        captionFor = { opponentFor(it).caption },
                        onCommit = { scope.launch { facade.setOpponentElo(it) } },
                    )
                    Text("Partidas: ${profile.gamesPlayed}")
                }
            }

            Text(
                "Conecte o Chessnut Go com o app oficial fechado. Mova uma peça para atualizar a posição.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun EloSlider(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onCommit: (Int) -> Unit,
    caption: String? = null,
    captionFor: ((Int) -> String)? = null,
) {
    var sliding by remember(value) { mutableStateOf(value.toFloat()) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${sliding.toInt()}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = sliding,
            onValueChange = { sliding = it },
            onValueChangeFinished = { onCommit(sliding.toInt()) },
            valueRange = min.toFloat()..max.toFloat(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilledTonalButton(onClick = {
                val next = (sliding.toInt() - 25).coerceIn(min, max)
                sliding = next.toFloat()
                onCommit(next)
            }) { Text("− 25") }
            FilledTonalButton(onClick = {
                val next = (sliding.toInt() + 25).coerceIn(min, max)
                sliding = next.toFloat()
                onCommit(next)
            }) { Text("+ 25") }
        }
        val live = captionFor?.invoke(sliding.toInt()) ?: caption
        if (live != null) {
            Text(live, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CoachBubble(phase: CoachPhase, text: String) {
    val label = when (phase) {
        CoachPhase.OPENING -> "Abertura"
        CoachPhase.MIDDLEGAME -> "Meio-jogo"
        CoachPhase.ENDGAME -> "Final"
        CoachPhase.POST_GAME -> "Depois da partida"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF769656),
                fontWeight = FontWeight.SemiBold,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PlayerStrip(name: String, badge: String, badgeColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(32.dp).background(badgeColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(badge, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}
