package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private data class Lesson(val title: String, val piece: Char)

private val CURRICULUM = listOf(
    "Iniciante" to listOf(
        Lesson("Como as peças se movem", 'R'),
        Lesson("Xeque e xeque-mate", 'K'),
        Lesson("Mate com dama", 'Q'),
        Lesson("Mate com torre", 'R'),
        Lesson("Peças penduradas", 'N'),
        Lesson("Os três princípios da abertura", 'P'),
    ),
    "Intermediário" to listOf(
        Lesson("Garfo", 'N'),
        Lesson("Cravada", 'B'),
        Lesson("Espeto e raio-X", 'R'),
        Lesson("Ataque descoberto", 'B'),
        Lesson("Estrutura de peões", 'P'),
        Lesson("Rei seguro, rei exposto", 'K'),
    ),
    "Avançado" to listOf(
        Lesson("Oposição e finais de peões", 'K'),
        Lesson("Lucena e Philidor", 'R'),
        Lesson("Bispo bom, bispo ruim", 'B'),
        Lesson("Planos no meio-jogo", 'Q'),
    ),
)

@Composable
fun LessonsScreen() {
    val total = CURRICULUM.sumOf { it.second.size }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenTitle("Biblioteca", "$total temas para construir seu xadrez")
        Text("As lições estão em preparação. Durante a partida, os conceitos já aparecem nas orientações do coach.",
            style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support))
        for ((level, lessons) in CURRICULUM) {
            Spacer(Modifier.height(18.dp))
            Text(level.uppercase(), style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.accent))
            lessons.forEachIndexed { index, lesson ->
                PaperCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("${index + 1}".padStart(2, '0'), style = MaterialTheme.typography.titleLarge.copy(color = ChessTier.colors.support))
                        Column(Modifier.weight(1f)) {
                            Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                            Text("Em preparação", style = MaterialTheme.typography.bodySmall)
                        }
                        PieceGlyph(lesson.piece, Modifier.size(44.dp))
                    }
                }
            }
        }
    }
}
