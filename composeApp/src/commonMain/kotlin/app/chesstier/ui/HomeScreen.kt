package app.chesstier.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.board.BoardPhase
import app.chesstier.data.GameRecord
import app.chesstier.data.playerScore

@Composable
fun HomeScreen(facade: TrainingFacade, onPlay: () -> Unit, onConnectBoard: () -> Unit) {
    val profile by facade.profile.collectAsState()
    val games by facade.recentGames.collectAsState()
    val link by facade.link.collectAsState()
    val battery by facade.battery.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenTitle("ChessTier", "Encontre a ideia por trás do lance.")
        PaperCard(Modifier.fillMaxWidth()) {
            Text("SEU MOMENTO DE XADREZ", style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.accent))
            Text("Jogue. Observe. Evolua.", style = MaterialTheme.typography.headlineSmall)
            Text("Uma partida com orientação no seu ritmo.", style = MaterialTheme.typography.bodyMedium)
            PaperButton("Ir para o tabuleiro", onPlay, Modifier.fillMaxWidth(), primary = true)
        }

        PaperCard(Modifier.fillMaxWidth()) {
            Text("SEU ELO", style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    profile.estimatedRating.toString(),
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 52.sp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "${profile.gamesPlayed} partidas",
                    style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support),
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox("Vitórias", profile.wins, ChessTier.colors.accent, Modifier.weight(1f))
                StatBox("Empates", profile.draws, ChessTier.colors.support, Modifier.weight(1f))
                StatBox("Derrotas", profile.losses, ChessTier.colors.accent, Modifier.weight(1f))
            }
        }

        PaperCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LineIcon(LineIconKind.Board, ChessTier.colors.ink, size = 26.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Tabuleiro", style = MaterialTheme.typography.titleMedium)
                    val status = when {
                        facade.simulatorOnly -> "Simulador (toque nas peças para jogar)"
                        link.phase == BoardPhase.Connected ->
                            "${link.deviceName ?: "Chessnut Go"} conectado" + (battery?.let { " · bateria ${it.percent}%" } ?: "")
                        else -> link.message
                    }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
                StatusDot(if (link.phase == BoardPhase.Connected) ChessTier.colors.accent else ChessTier.colors.accent)
            }
            if (!facade.simulatorOnly && link.phase != BoardPhase.Connected) {
                PaperButton("Conectar Chessnut Go", onConnectBoard, Modifier.fillMaxWidth())
            }
        }


        Text("Últimas partidas", style = MaterialTheme.typography.titleLarge)
        if (games.isEmpty()) {
            Text(
                "Nenhuma partida ainda. A primeira fica guardada aqui, com o PGN e a revisão ${if (LocalCoach.current.feminine) "da" else "do"} ${LocalCoach.current.name}.",
                style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support),
            )
        } else {
            games.take(8).forEach { game ->
                GameRow(game, onReview = if (game.keyMoments.isNotEmpty()) ({ if (facade.openReview(game)) onPlay() }) else null)
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(
        modifier.background(ChessTier.colors.background, RoundedCornerShape(12.dp)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value.toString(), style = MaterialTheme.typography.titleLarge.copy(color = color))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun GameRow(game: GameRecord, onReview: (() -> Unit)? = null) {
    val score = playerScore(game.result, game.userColor)
    val (label, color) = when (score) {
        1.0 -> "V" to ChessTier.colors.accent
        0.0 -> "D" to ChessTier.colors.accent
        else -> "E" to ChessTier.colors.support
    }
    val moves = game.pgn.lines().lastOrNull { !it.startsWith("[") && it.isNotBlank() }
        ?.split(" ")?.count { it.isNotBlank() && !it.endsWith(".") && it !in setOf("1-0", "0-1", "1/2-1/2", "*") } ?: 0
    Row(
        Modifier.fillMaxWidth().background(ChessTier.colors.bubble, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).background(color, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.bubble, fontWeight = FontWeight.SemiBold))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${if (game.userColor == "white") "Brancas" else "Pretas"} contra Elo ${game.engineElo}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
            Text("${game.playedAt.take(10)} · ${(moves + 1) / 2} lances", style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(game.result, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
            onReview?.let {
                Text(
                    "Rever",
                    style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.accent, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable(onClick = it).padding(top = 4.dp),
                )
            }
        }
    }
}
