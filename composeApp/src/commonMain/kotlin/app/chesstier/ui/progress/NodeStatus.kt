package app.chesstier.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeNode
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.ui.NightColors
import app.chesstier.ui.ChessTier

/** Ícone do selo de estado: desenhado, para não depender de glifo da fonte. */
enum class StatusIcon { LOCK, RING, HALF, CHECK }

/** Cores do selo (fundo e texto) e o ícone de um estado, já no tema pedido. */
class StatusStyle(val background: Color, val foreground: Color, val icon: StatusIcon)

/**
 * Os 4 estados que "Meu progresso" mostra (AC-AUL-34). Cada um tem cor e ícone próprios, para não depender só da cor:
 * Bloqueado cinza + cadeado, Disponível azul + círculo vazio, Praticando laranja + meio círculo, Dominado verde + visto.
 * "Apresentado" (o coach já explicou) conta como Praticando: segue em andamento, só o texto muda.
 */
enum class NodeStatus {
    BLOCKED, AVAILABLE, PRACTICING, MASTERED;

    /** Contraste AA medido em `ProgressTextsTest`: texto do selo ≥ 4,5:1 e selo contra o cartão ≥ 3:1, em dia e noite. */
    fun style(night: Boolean): StatusStyle = when (this) {
        BLOCKED -> if (night) StatusStyle(Color(0xFFA9A496), NIGHT_INK, StatusIcon.LOCK) else StatusStyle(Color(0xFF4A4F5C), DAY_PAPER, StatusIcon.LOCK)
        AVAILABLE -> if (night) StatusStyle(Color(0xFF7FB2F0), NIGHT_INK, StatusIcon.RING) else StatusStyle(Color(0xFF1F5FA8), DAY_PAPER, StatusIcon.RING)
        PRACTICING -> if (night) StatusStyle(Color(0xFFF09A4E), NIGHT_INK, StatusIcon.HALF) else StatusStyle(Color(0xFF9A4A00), DAY_PAPER, StatusIcon.HALF)
        MASTERED -> if (night) StatusStyle(Color(0xFF6FBF8A), NIGHT_INK, StatusIcon.CHECK) else StatusStyle(Color(0xFF2F7D4F), DAY_PAPER, StatusIcon.CHECK)
    }

    companion object {
        private val NIGHT_INK = Color(0xFF161A23)
        private val DAY_PAPER = Color(0xFFFBF8F1)

        fun of(book: KnowledgeBook, node: KnowledgeNode): NodeStatus = when {
            book.isAvailable(node) -> AVAILABLE
            else -> when (book.state(node.id)) {
                KnowledgeState.LOCKED -> BLOCKED
                KnowledgeState.PRESENTED, KnowledgeState.PRACTICING -> PRACTICING
                KnowledgeState.MASTERED -> MASTERED
            }
        }
    }
}

/** Selo de estado de um nó: ícone + rótulo, nas cores do estado e do tema em uso. */
@Composable
fun StatusTag(text: String, status: NodeStatus) {
    val s = status.style(ChessTier.colors === NightColors)
    Row(
        Modifier.background(s.background, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusGlyph(s.icon, s.foreground)
        Text(text, style = MaterialTheme.typography.labelSmall.copy(color = s.foreground, letterSpacing = 0.4.sp))
    }
}

@Composable
private fun StatusGlyph(icon: StatusIcon, color: Color) {
    Canvas(Modifier.size(12.dp)) {
        val w = size.width
        val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round)
        when (icon) {
            StatusIcon.LOCK -> {
                drawRoundRect(color, Offset(w * 0.15f, w * 0.47f), Size(w * 0.7f, w * 0.43f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
                drawArc(color, 180f, 180f, false, Offset(w * 0.28f, w * 0.08f), Size(w * 0.44f, w * 0.7f), style = stroke)
            }
            StatusIcon.RING -> drawCircle(color, w * 0.4f, style = stroke)
            StatusIcon.HALF -> {
                drawCircle(color, w * 0.4f, style = stroke)
                drawArc(color, 90f, 180f, true, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.8f))
            }
            StatusIcon.CHECK -> drawPath(
                Path().apply { moveTo(w * 0.12f, w * 0.55f); lineTo(w * 0.4f, w * 0.82f); lineTo(w * 0.9f, w * 0.2f) },
                color, style = stroke,
            )
        }
    }
}
