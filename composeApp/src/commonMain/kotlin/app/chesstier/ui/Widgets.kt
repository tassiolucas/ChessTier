package app.chesstier.ui

import app.chesstier.coach.writer.parseTermMarks
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource

/**
 * Retrato da coach atual ([LocalCoach]): a ilustração recortada no espaço,
 * com moldura fina e plaquinha com o nome, como foto colada no jornal.
 */
@Composable
fun CoachPortrait(modifier: Modifier = Modifier, coach: CoachCharacter = LocalCoach.current) {
    val veil = ChessTier.colors.bubble.copy(alpha = 0.55f)
    Box(
        modifier
            .shadow(3.dp)
            .background(ChessTier.colors.bubble)
            .border(2.dp, ChessTier.colors.accent),
    ) {
        Image(
            painter = painterResource(coach.portrait),
            contentDescription = "Retrato de ${coach.name}",
            contentScale = ContentScale.Crop,
            alignment = coach.portraitFocus,
            modifier = Modifier.fillMaxSize().padding(2.dp),
        )
        Canvas(Modifier.fillMaxSize()) {
            drawRect(veil, Offset(6f, 6f), Size(size.width - 12f, size.height - 12f), style = Stroke(1.5f))
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .background(ChessTier.colors.bubble)
                .border(1.dp, ChessTier.colors.accent)
                .padding(horizontal = 12.dp, vertical = 2.dp),
        ) {
            Text(coach.name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

/** Balão de fala retangular, como um bilhete de papel. */
@Composable
fun SpeechBubble(
    text: String,
    modifier: Modifier = Modifier,
    emphasis: Float = 1f,
    /** Chamado com o termo (como escrito na fala) quando o jogador toca num `[[termo]]` sublinhado. */
    onTermClick: ((String) -> Unit)? = null,
) {
    Box(
        modifier
            .alpha(emphasis)
            .shadow(1.dp)
            .background(ChessTier.colors.bubble)
            .border(1.dp, ChessTier.colors.line)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        // Tamanho de leitura calma, como num bilhete: menor que o corpo do app.
        Text(
            speechWithTerms(text, onTermClick),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
        )
    }
}

/**
 * Fala com os `[[termos]]` sublinhados em tinta ferrugem. Com [onTermClick], cada termo vira link
 * (toque abre o glossário); sem ele, só aparece sublinhado.
 */
@Composable
fun speechWithTerms(text: String, onTermClick: ((String) -> Unit)?): AnnotatedString {
    val parsed = remember(text) { parseTermMarks(text) }
    val handler by rememberUpdatedState(onTermClick)
    val linkStyle = TextLinkStyles(
        SpanStyle(color = ChessTier.colors.accent, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium),
    )
    return remember(parsed, onTermClick != null) {
        buildAnnotatedString {
            var cursor = 0
            for (span in parsed.spans) {
                append(parsed.plain.substring(cursor, span.start))
                if (onTermClick != null) {
                    withLink(LinkAnnotation.Clickable(span.term, linkStyle) { handler?.invoke(span.term) }) {
                        append(span.term)
                    }
                } else {
                    withStyle(linkStyle.style!!) { append(span.term) }
                }
                cursor = span.end
            }
            append(parsed.plain.substring(cursor))
        }
    }
}

/**
 * Conversa com a coach em ordem de chegada: a fala mais nova fica embaixo e as anteriores
 * acima. É rolável para reler o que ficou para trás; ao chegar fala nova, rola até ela.
 *
 * @param lines falas com a mais recente primeiro (como o facade fornece)
 */
@Composable
fun CoachFeed(lines: List<String>, modifier: Modifier = Modifier, onTermClick: ((String) -> Unit)? = null) {
    val chronological = lines.asReversed()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Rola até a fala nova sempre que chega uma (o 1º item da lista do facade é a mais nova).
    androidx.compose.runtime.LaunchedEffect(lines.size, lines.firstOrNull()) {
        if (chronological.isEmpty()) return@LaunchedEffect
        // scrollOffset grande = encostar no fim da última fala (a lista limita sozinha).
        listState.animateScrollToItem(chronological.lastIndex, scrollOffset = 100_000)
    }
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = modifier,
        state = listState,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(
            count = chronological.size,
            // Chave estável: posição contada a partir da fala mais antiga ainda guardada.
            key = { i -> "${lines.size - i}:${chronological[i].hashCode()}" },
        ) { i ->
            val isNewest = i == chronological.lastIndex
            // Entrada: fade + leve subida. O balão já nasce com a altura final,
            // então a rolagem até o fim acerta de primeira.
            val appear = remember { androidx.compose.animation.core.Animatable(if (isNewest) 0f else 1f) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                appear.animateTo(1f, androidx.compose.animation.core.tween(380))
            }
            SpeechBubble(
                chronological[i],
                onTermClick = onTermClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = appear.value
                        translationY = (1f - appear.value) * 10.dp.toPx()
                    },
            )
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
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(14.dp))
            .background(ChessTier.colors.bubble)
            .clickable(role = Role.Button, enabled = enabled, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(kind, ChessTier.colors.ink, size = size * 0.5f)
    }
}

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .background(ChessTier.colors.bubble, RoundedCornerShape(20.dp))
            .border(1.dp, ChessTier.colors.line, RoundedCornerShape(20.dp))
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
    val bg = if (primary) ChessTier.colors.accent else ChessTier.colors.bubble
    val fg = if (primary) ChessTier.colors.bubble else ChessTier.colors.ink
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, if (primary) ChessTier.colors.accent else ChessTier.colors.support, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(color = fg), textAlign = TextAlign.Center)
    }
}

/** Título de tela com o filete em ferrugem embaixo. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support))
        }
    }
}

/** Selo pequeno (ex.: "Em breve", "Dominada"). */
@Composable
fun Tag(text: String, color: Color = ChessTier.colors.accent) {
    Box(Modifier.background(color, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.bubble, letterSpacing = 0.4.sp))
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
                .heightIn(max = 680.dp)
                .shadow(12.dp, RoundedCornerShape(18.dp))
                .background(ChessTier.colors.bubble, RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                title,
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
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}
