package app.chesster.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.chesster.resources.Res
import app.chesster.resources.piece_bn
import org.jetbrains.compose.resources.painterResource

const val COACH_NAME = "Caíssa"

/**
 * Retrato da coach: um emblema original (cavalo em relevo sobre fundo ardósia,
 * moldura em ferrugem e plaquinha com o nome). Troque por uma ilustração própria
 * quando tiver uma.
 */
@Composable
fun CoachPortrait(modifier: Modifier = Modifier) {
    val knight = painterResource(Res.drawable.piece_bn)
    Box(
        modifier
            .shadow(3.dp)
            .background(Brush.linearGradient(listOf(Color(0xFF6B6F72), Color(0xFF3D4246), Color(0xFF2F3337))))
            .border(2.dp, Paper.Rust),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Linhas finas em leque, como uma gravura.
            val c = Offset(size.width * 0.5f, size.height * 0.42f)
            for (i in 0 until 48) {
                val a = i / 48f * 6.2832f
                drawLine(
                    Color.White.copy(alpha = 0.05f),
                    c,
                    Offset(c.x + kotlin.math.cos(a) * size.height, c.y + kotlin.math.sin(a) * size.height),
                    strokeWidth = 1.2f,
                )
            }
            drawCircle(Paper.Light.copy(alpha = 0.10f), radius = size.width * 0.36f, center = c)
            drawCircle(Paper.Light.copy(alpha = 0.35f), radius = size.width * 0.36f, center = c, style = Stroke(2f))
            val side = size.width * 0.62f
            translate(c.x - side / 2, c.y - side / 2) {
                with(knight) { draw(Size(side, side), colorFilter = ColorFilter.tint(Paper.Light)) }
            }
            drawRect(Paper.Rust.copy(alpha = 0.6f), Offset(6f, 6f), Size(size.width - 12f, size.height - 12f), style = Stroke(1.5f))
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .background(Paper.Light)
                .border(1.dp, Paper.Rust)
                .padding(horizontal = 12.dp, vertical = 2.dp),
        ) {
            Text(COACH_NAME, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

/** Balão de fala retangular, como um bilhete de papel. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier, emphasis: Float = 1f) {
    Box(
        modifier
            .alpha(emphasis)
            .shadow(1.dp)
            .background(Paper.Bubble)
            .border(1.dp, Paper.BubbleBorder)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        // Tamanho de leitura calma, como num bilhete: menor que o corpo do app.
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp))
    }
}

/**
 * Pilha de falas: a mais recente em cima, as anteriores logo abaixo (um pouco mais claras).
 * Sem cortar texto: se faltar altura, as falas mais antigas é que ficam de fora.
 */
@Composable
fun CoachFeed(lines: List<String>, modifier: Modifier = Modifier) {
    val gap = 6.dp
    // Layout próprio: empilha as falas de cima para baixo e só mostra as que cabem inteiras.
    androidx.compose.ui.layout.Layout(
        modifier = modifier.clipToBounds(),
        content = {
            lines.take(4).forEachIndexed { i, line ->
                key(line) {
                    // Começa invisível e entra com fade + expansão (como um bilhete chegando).
                    val state = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
                    AnimatedVisibility(
                        visibleState = state,
                        enter = fadeIn(androidx.compose.animation.core.tween(380)) +
                            expandVertically(androidx.compose.animation.core.tween(320)),
                    ) {
                        SpeechBubble(line, Modifier.fillMaxWidth(), emphasis = if (i == 0) 1f else 0.82f)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val childConstraints = constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val placeables = measurables.map { it.measure(childConstraints) }
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        var y = 0
        val visible = mutableListOf<Pair<androidx.compose.ui.layout.Placeable, Int>>()
        for ((i, p) in placeables.withIndex()) {
            val top = if (i == 0) 0 else y + gapPx
            // A fala mais nova sempre aparece; as antigas só se couberem inteiras.
            if (i > 0 && top + p.height > maxH) break
            visible += p to top
            y = top + p.height
        }
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else y
        layout(constraints.maxWidth, height) {
            visible.forEach { (p, top) -> p.placeRelative(0, top) }
        }
    }
}

@Composable
fun SquareIconButton(
    kind: LineIconKind,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
) {
    Box(
        modifier
            .size(size)
            .border(1.dp, Paper.InkFaint)
            .background(Paper.Light.copy(alpha = 0.35f))
            .clickable(onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(kind, Paper.Ink, size = size * 0.5f)
    }
}

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .shadow(3.dp, RoundedCornerShape(6.dp))
            .background(Paper.Light, RoundedCornerShape(6.dp))
            .border(1.dp, Paper.BubbleBorder, RoundedCornerShape(6.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Botão de texto em papel. [primary] usa ferrugem. */
@Composable
fun PaperButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val bg = if (primary) Paper.Rust else Paper.Light
    val fg = if (primary) Paper.Light else Paper.Ink
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .background(bg, RoundedCornerShape(4.dp))
            .border(1.dp, if (primary) Paper.Rust else Paper.InkFaint, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(color = fg))
    }
}

/** Título de tela com o filete em ferrugem embaixo. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Box(Modifier.padding(vertical = 10.dp).width(120.dp).height(2.dp).background(Paper.Rust))
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(color = Paper.InkSoft), textAlign = TextAlign.Center)
        }
    }
}

/** Selo pequeno (ex.: "Em breve", "Dominada"). */
@Composable
fun Tag(text: String, color: Color = Paper.Rust) {
    Box(Modifier.background(color).padding(horizontal = 8.dp, vertical = 1.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall.copy(color = Paper.Light, letterSpacing = 0.4.sp))
    }
}

/** Diálogo em cartão de papel, com título em versalete. */
@Composable
fun PaperDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(12.dp, RoundedCornerShape(18.dp))
                .background(Paper.Light, RoundedCornerShape(18.dp))
                .padding(horizontal = 26.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            content()
        }
    }
}

@Composable
fun StatusDot(color: Color) {
    Box(Modifier.size(9.dp).background(color, RoundedCornerShape(50)))
}

@Composable
fun LabeledRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = Paper.InkSoft))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}
