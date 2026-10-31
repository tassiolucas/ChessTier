package app.chesster.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesster.TrainingFacade
import app.chesster.board.MockChessnutBoard
import app.chesster.game.PlayerColor
import kotlinx.coroutines.launch

@Composable
fun ChessTerApp(facade: TrainingFacade) {
    val profile by facade.profile.collectAsState()
    val coach by facade.coachText.collectAsState()
    var uci by remember { mutableStateOf("e2e4") }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    MaterialTheme {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ChessTer", style = MaterialTheme.typography.headlineSmall)
            Text("Motor humano (Maia/Lc0) + coach LLM + tabuleiro Chessnut")

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Rating estimado: ${profile.estimatedRating}")
                    Text("Elo do oponente: ${profile.engineElo}")
                    Text("Partidas: ${profile.gamesPlayed}")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch { facade.startGame(PlayerColor.WHITE) }
                }) { Text("Brancas") }
                Button(onClick = {
                    scope.launch { facade.startGame(PlayerColor.BLACK) }
                }) { Text("Pretas") }
            }

            OutlinedTextField(
                value = uci,
                onValueChange = { uci = it },
                label = { Text("Lance UCI (simulador/mock)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = {
                scope.launch {
                    runCatching { facade.simulateUci(uci) }
                }
            }) { Text("Enviar lance") }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Coach", style = MaterialTheme.typography.titleMedium)
                    Text(coach)
                }
            }

            Text(
                "No dispositivo real, use BOARD_MODE=ble e mova as peças no Chessnut Go.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

fun createDefaultFacade(): TrainingFacade =
    TrainingFacade(board = MockChessnutBoard())
