package app.chesstier.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.badge.BadgeEvent
import app.chesstier.badge.ConceptCatalog
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Coluna de coordenadas à esquerda do tabuleiro: zero, as coordenadas ficam dentro das casas (redesign 04). */
internal val BoardGutter = 0.dp

/** Tempo que o selo comum fica na tela; o de primeira vez fica um pouco mais. */
const val BADGE_HOLD_MS = 1500L
const val BADGE_FIRST_HOLD_MS = 2200L

/**
 * Selo de conceito sobre o tabuleiro, como um carimbo de tinta: entra com mola e brilho, some sozinho.
 * Cobre a mesma área que [ChessBoardView] (use `Modifier.matchParentSize()` num Box com o tabuleiro) e
 * não captura toques. [flip] vira o tabuleiro (jogador de pretas).
 */
@Composable
fun ConceptBadgeOverlay(
    event: BadgeEvent?,
    flip: Boolean,
    modifier: Modifier = Modifier,
    holdMs: Long? = null,
    onFinished: () -> Unit = {},
) {
    if (event == null) {
        Box(modifier)
        return
    }
    // Chave no evento: um selo novo reinicia as animações.
    androidx.compose.runtime.key(event) {
        BadgeContent(event, flip, modifier, holdMs ?: if (event.firstTime) BADGE_FIRST_HOLD_MS else BADGE_HOLD_MS, onFinished)
    }
}

@Composable
private fun BadgeContent(event: BadgeEvent, flip: Boolean, modifier: Modifier, holdMs: Long, onFinished: () -> Unit) {
    val scale = remember { Animatable(0.35f) }
    val alpha = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)) }
            launch { glow.animateTo(1f, tween(holdMs.toInt(), easing = LinearEasing)) }
            launch {
                alpha.animateTo(1f, tween(140))
                // Fica visível até faltar o tempo do fade final, que fecha [holdMs].
                delay((holdMs - 140 - 260).coerceAtLeast(0L))
                alpha.animateTo(0f, tween(260))
            }
        }
        finished()
    }

    val label = ConceptCatalog.badgeLabel(event.conceptId)
    val file = event.square[0] - 'a'
    val rank = event.square[1].digitToInt()
    val col = if (flip) 7 - file else file
    val row = if (flip) rank - 1 else 8 - rank
    val gutterPx = with(LocalDensity.current) { BoardGutter.toPx() }
    val marginPx = with(LocalDensity.current) { 6.dp.toPx() }
    val accent = ChessTier.colors.accent

    Box(modifier) {
        // Brilho e anel de tinta na casa, atrás do carimbo.
        Canvas(Modifier.fillMaxSize()) {
            val cell = (size.width - gutterPx) / 8f
            val center = Offset(gutterPx + (col + 0.5f) * cell, (row + 0.5f) * cell)
            val g = glow.value.coerceIn(0f, 1f)
            val a = alpha.value.coerceIn(0f, 1f)
            val reach = cell * (if (event.firstTime) 1.5f else 1.1f)
            // Pulso suave: sobe e desce uma vez durante a exibição.
            val pulse = sin(g * PI.toFloat())
            drawCircle(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = (0.2f + 0.5f * pulse) * a), accent.copy(alpha = 0f)),
                    center = center,
                    radius = reach,
                ),
                radius = reach,
                center = center,
            )
            // Anel de tinta que se abre enquanto o selo está na tela.
            drawCircle(
                accent.copy(alpha = 0.75f * (1f - g * 0.6f) * a),
                radius = cell * (0.38f + 0.2f * g),
                center = center,
                style = Stroke(width = cell * (if (event.firstTime) 0.07f else 0.045f)),
            )
        }
        Layout(
            content = {
                BadgeStamp(
                    label,
                    event.firstTime,
                    Modifier.graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        this.alpha = alpha.value.coerceIn(0f, 1f)
                        rotationZ = if (event.firstTime) -3f else -2f
                    },
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val cell = (width - gutterPx) / 8f
            // The stamp is tilted, so its corners reach past its width: keep a second margin free for them (#475).
            val stamp = measurables[0].measure(Constraints(maxWidth = (width - 8 * marginPx).toInt().coerceAtLeast(0)))
            val cx = gutterPx + (col + 0.5f) * cell
            val cy = (row + 0.5f) * cell
            val x = (cx - stamp.width / 2f).coerceIn(2 * marginPx, (width - 2 * marginPx - stamp.width).coerceAtLeast(2 * marginPx))
            // Acima da casa; na fila do topo, abaixo dela.
            val above = cy - cell * 0.55f - stamp.height
            val y = if (above >= 0f) above else cy + cell * 0.55f
            layout(width, height) {
                stamp.place(IntOffset(x.toInt(), y.toInt().coerceIn(0, (height - stamp.height).coerceAtLeast(0))))
            }
        }
    }
}

/** O carimbo em si: bilhete de papel com moldura dupla em tinta; o de primeira vez é cheio, em ferrugem. */
@Composable
fun BadgeStamp(label: String, firstTime: Boolean, modifier: Modifier = Modifier) {
    val fill = if (firstTime) ChessTier.colors.accent else ChessTier.colors.bubble
    val ink = if (firstTime) ChessTier.colors.bubble else ChessTier.colors.accent
    Box(
        modifier
            .shadow(if (firstTime) 8.dp else 4.dp)
            .background(fill.copy(alpha = 0.97f))
            .border(2.dp, if (firstTime) ChessTier.colors.ink else ChessTier.colors.accent)
            .padding(3.dp)
            .border(1.dp, ink.copy(alpha = 0.8f))
            .padding(horizontal = if (firstTime) 16.dp else 12.dp, vertical = if (firstTime) 8.dp else 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (firstTime) {
                Text(
                    "NOVO CONHECIMENTO!",
                    style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.bubble, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Text(
                if (firstTime) label else label.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = ink,
                    fontSize = if (firstTime) 20.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = if (firstTime) 0.5.sp else 1.sp,
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
