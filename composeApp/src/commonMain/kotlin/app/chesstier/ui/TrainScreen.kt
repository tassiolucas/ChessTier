package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade

@Composable
fun TrainScreen(facade: TrainingFacade) {
    val games by facade.recentGames.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenTitle("Treinar", "Exercícios tirados das suas próprias partidas")
        TrainCard(
            "Revise seus erros",
            "Volte às posições em que você errou e encontre o lance certo, com ${LocalCoach.current.withArticle} explicando a ideia.",
            if (games.isEmpty()) "Jogue uma partida para começar" else "${games.size} partidas guardadas",
        )
        TrainCard(
            "Táticas do seu jogo",
            "Garfos, cravadas e ataques duplos que apareceram (ou passaram batido) nas suas partidas.",
            null,
        )
        TrainCard(
            "Repertório de aberturas",
            "As aberturas que você joga, lance a lance, até sair do livro sem pensar.",
            null,
        )
        TrainCard(
            "Finais essenciais",
            "Rei e peão, Lucena, Philidor: jogue no Chessnut Go contra o motor até acertar.",
            null,
        )
    }
}

@Composable
private fun TrainCard(title: String, body: String, status: String?) {
    PaperCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Tag("EM BREVE", Paper.InkFaint)
        }
        Text(body, style = MaterialTheme.typography.bodyMedium)
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
