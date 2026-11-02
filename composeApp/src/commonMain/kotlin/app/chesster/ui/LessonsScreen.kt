package app.chesster.ui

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
    val pieces = piecePainters()
    val total = CURRICULUM.sumOf { it.second.size }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenTitle("Aulas", "Você concluiu 0 de $total aulas.")
        for ((level, lessons) in CURRICULUM) {
            Spacer(Modifier.height(12.dp))
            Text(level.uppercase(), style = MaterialTheme.typography.labelSmall.copy(color = Paper.Ink))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Paper.Rust))
            lessons.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                    pair.forEachIndexed { i, lesson ->
                        LessonNode(lesson, pieces[lesson.piece], Modifier.weight(1f))
                        if (i == 0) {
                            // Trilha pontilhada ligando as aulas.
                            Canvas(Modifier.size(width = 36.dp, height = 70.dp)) {
                                drawLine(
                                    Paper.InkFaint,
                                    Offset(0f, size.height / 2),
                                    Offset(size.width, size.height / 2),
                                    strokeWidth = 2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)),
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f).padding(start = 36.dp))
                }
            }
        }
    }
}

@Composable
private fun LessonNode(lesson: Lesson, painter: androidx.compose.ui.graphics.painter.Painter?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
            if (painter != null) {
                Canvas(Modifier.size(64.dp)) {
                    with(painter) { draw(size, alpha = 0.55f) }
                }
            }
        }
        Tag("EM BREVE", Paper.InkFaint)
        Text(lesson.title, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
