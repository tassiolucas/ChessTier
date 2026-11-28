package app.chesstier.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeNode
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.knowledge.Tier
import app.chesstier.knowledge.Track
import app.chesstier.ui.ChessTier
import app.chesstier.ui.FullScreenFrame
import app.chesstier.ui.ScreenTitle
import app.chesstier.ui.hairline

/** Textos da tela de progresso (#60, AC-AUL-33). */
object ProgressTexts {
    const val TITLE = "Meu progresso"
    const val EXERCISE_ONLY = "praticado só por exercício"
    const val EXERCISE_SUFFIX = " (exercícios)"
    const val GAME_SUFFIX = " (partidas)"

    /**
     * "Libera com: Desvio (exercícios)": o que libera o nó, marcando cada pré-requisito: "(exercícios)" no praticado só por exercício, "(partidas)" nos demais, para a marca não parecer valer para a lista toda (AC-AUL-35). O de exercício conta como
     * cumprido (o motor não o trava, AC-AUL-30), então o cartão do dependente precisa dizer isso para não parecer contradição (AC-AUL-34).
     * Null quando nenhum pré-requisito é só de exercício.
     */
    fun unlockedWith(node: KnowledgeNode): String? {
        val pre = node.prerequisites.mapNotNull { KnowledgeTree.byId(it) }
        if (pre.none { it.exerciseOnly }) return null
        return "Libera com: " + pre.joinToString(", ") { it.title + if (it.exerciseOnly) EXERCISE_SUFFIX else GAME_SUFFIX }
    }
    fun state(state: KnowledgeState) = when (state) {
        KnowledgeState.LOCKED -> "Bloqueado"
        KnowledgeState.PRESENTED -> "Apresentado"
        KnowledgeState.PRACTICING -> "Praticando"
        KnowledgeState.MASTERED -> "Dominado"
    }
    const val AVAILABLE = "Disponível"
    /** Rótulo do nó: "Disponível" quando está bloqueado só no estado gravado mas os pré-requisitos já estão dominados (AC-AUL-34). */
    fun label(book: KnowledgeBook, node: KnowledgeNode) = if (book.isAvailable(node)) AVAILABLE else state(book.state(node.id))
    fun summary(tier: Tier, mastered: Int, total: Int) = "Nível ${tier.title} · $mastered de $total dominados"
    fun trackCount(mastered: Int, total: Int) = "$mastered/$total"
}

/** Progresso do aluno na árvore de conhecimento: as 4 trilhas com o estado de cada nó. */
@Composable
fun KnowledgeProgressScreen(facade: TrainingFacade, onBack: () -> Unit) {
    val book by facade.knowledge.collectAsState()
    FullScreenFrame(onBack) { KnowledgeProgressContent(book) }
}

@Composable
fun KnowledgeProgressContent(book: KnowledgeBook, modifier: Modifier = Modifier) {
    val nodes = KnowledgeTree.nodes
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenTitle(ProgressTexts.TITLE, ProgressTexts.summary(Tier.of(book), book.mastered.size, nodes.size))
        Track.entries.forEach { track -> TrackSection(track, nodes.filter { it.track == track }, book) }
    }
}

@Composable
private fun TrackSection(track: Track, nodes: List<KnowledgeNode>, book: KnowledgeBook) {
    val mastered = nodes.count { book.state(it.id) == KnowledgeState.MASTERED }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(track.title, style = MaterialTheme.typography.titleLarge)
            Text(ProgressTexts.trackCount(mastered, nodes.size), style = MaterialTheme.typography.labelLarge.copy(color = ChessTier.colors.support))
        }
        nodes.forEach { NodeRow(it, book) }
    }
}

@Composable
private fun NodeRow(node: KnowledgeNode, book: KnowledgeBook) {
    Row(
        Modifier.fillMaxWidth().hairline(ChessTier.colors.line).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(node.title, style = MaterialTheme.typography.bodyLarge)
            if (node.exerciseOnly) {
                Text(ProgressTexts.EXERCISE_ONLY, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support))
            }
            ProgressTexts.unlockedWith(node)?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support)) }
        }
        StatusTag(ProgressTexts.label(book, node), NodeStatus.of(book, node))
    }
}
