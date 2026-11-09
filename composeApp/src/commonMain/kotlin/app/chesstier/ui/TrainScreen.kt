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
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    val book by facade.knowledge.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenTitle("Sua evolução", "Conhecimento que nasce das suas partidas")
        PaperCard(Modifier.fillMaxWidth()) {
            Text("PRÓXIMO PASSO", style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.accent))
            Text(if (games.isEmpty()) "Comece com uma partida" else "Observe uma ideia por partida", style = MaterialTheme.typography.titleLarge)
            Text("Jogue com o coach para conhecer e praticar os conceitos abaixo. Sua evolução é registrada automaticamente.", style = MaterialTheme.typography.bodyMedium)
        }
        KnowledgeCard(book)
        var expanded by remember { mutableStateOf(false) }
        PaperButton(if (expanded) "Ocultar próximos recursos" else "Em desenvolvimento · 4 recursos", { expanded = !expanded }, Modifier.fillMaxWidth())
        if (expanded) {
            TrainCard("Revisão guiada", "Exercícios a partir das posições das suas partidas.", "${games.size} partidas guardadas")
            TrainCard("Táticas do seu jogo", "Reconheça garfos, cravadas e ataques duplos.", null)
            TrainCard("Repertório de aberturas", "Construa e pratique suas escolhas.", null)
            TrainCard("Finais essenciais", "Explore posições fundamentais no tabuleiro.", null)
        }
    }
}

@Composable
private fun TrainCard(title: String, body: String, status: String?) {
    PaperCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Tag("EM BREVE", ChessTier.colors.support)
        }
        Text(body, style = MaterialTheme.typography.bodyMedium)
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

/** "Meu xadrez": tier atual e as trilhas de conhecimentos (#11). */
@Composable
private fun KnowledgeCard(book: app.chesstier.knowledge.KnowledgeBook) {
    val tier = app.chesstier.knowledge.Tier.of(book)
    val next = app.chesstier.knowledge.Tier.entries.getOrNull(tier.ordinal + 1)
    PaperCard(Modifier.fillMaxWidth()) {
        Text("MEU XADREZ", style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(tier.title, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(12.dp))
            Text(
                "${book.mastered.size} conhecimentos dominados" + (next?.let { " · próximo nível: ${it.title}" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        var showAll by remember { mutableStateOf(false) }
        PaperButton(if (showAll) "Recolher conhecimentos" else "Explorar conhecimentos", { showAll = !showAll }, Modifier.fillMaxWidth())
        if (showAll) for (track in app.chesstier.knowledge.Track.entries) {
            Text(track.title.uppercase(), style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.accent), modifier = Modifier.padding(top = 8.dp))
            for (node in app.chesstier.knowledge.KnowledgeTree.nodes.filter { it.track == track }) {
                val p = book.of(node.id)
                val (label, color) = when (p.state) {
                    app.chesstier.knowledge.KnowledgeState.LOCKED -> "a descobrir" to ChessTier.colors.support
                    app.chesstier.knowledge.KnowledgeState.PRESENTED -> "apresentado" to ChessTier.colors.support
                    app.chesstier.knowledge.KnowledgeState.PRACTICING -> "praticando ${p.gamesUsed}/${node.masteryRule.gamesToMaster}" to ChessTier.colors.accent
                    app.chesstier.knowledge.KnowledgeState.MASTERED -> "dominado" to ChessTier.colors.accent
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(color)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        node.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (p.state == app.chesstier.knowledge.KnowledgeState.LOCKED) ChessTier.colors.support else ChessTier.colors.ink,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(label, style = MaterialTheme.typography.labelSmall.copy(color = color))
                }
            }
        }
    }
}
