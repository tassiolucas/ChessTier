package app.chesstier.academy.training

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.MoveHighlight
import app.chesstier.chess.BoardOrientation
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.game.PlayerColor
import app.chesstier.training.session.TrainingArrow
import app.chesstier.training.session.TrainingArrowKind
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.bad
import app.chesstier.ui.good

private val BORDER = 2.dp
private val SHADOW = 5.dp

/** Card of the design: square corners, 2 dp ink border and a hard shadow. [stack] draws that many cards peeking out behind it. */
@Composable
internal fun HardCard(modifier: Modifier = Modifier, shadow: Dp = SHADOW, stack: Int = 0, content: @Composable ColumnScope.() -> Unit) {
    val c = ChessTier.colors
    val reach = if (stack > 0) STACK_STEP * stack else shadow
    Column(
        modifier.padding(end = reach, bottom = reach)
            .drawBehind {
                val step = STACK_STEP.toPx()
                if (stack == 0) drawRect(c.ink, Offset(shadow.toPx(), shadow.toPx()), size)
                else for (i in stack downTo 1) {
                    drawRect(c.bubble, Offset(step * i, step * i), size)
                    drawRect(c.ink, Offset(step * i, step * i), size, style = Stroke(BORDER.toPx()))
                }
            }
            .background(c.bubble).border(BORDER, c.ink).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

private val STACK_STEP = 6.dp

/** Button of the design: square, 46 dp, one line. [primary] fills with ink. */
@Composable
internal fun TrainingButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false) {
    val c = ChessTier.colors
    Box(
        modifier.height(46.dp).background(if (primary) c.ink else c.bubble).border(BORDER, c.ink)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = ChessTier.type.action.copy(color = if (primary) c.background else c.ink, fontSize = 15.sp), maxLines = 1) }
}

@Composable
internal fun ButtonRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)

/** Small label chip: concept tag or "Você jogou" / "A linha pede". [color] tints border and text. */
@Composable
internal fun ConceptChip(text: String, modifier: Modifier = Modifier, color: Color = ChessTier.colors.ink, filled: Boolean = false) {
    val c = ChessTier.colors
    Box(
        modifier.background(if (filled) color else c.bubble).border(BORDER, color).padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = ChessTier.type.action.copy(color = if (filled) c.bubble else color, fontSize = 13.sp), maxLines = 1) }
}

@Composable
internal fun Overline(text: String, modifier: Modifier = Modifier, color: Color = ChessTier.colors.support, align: TextAlign? = null) =
    Text(text.uppercase(), modifier, style = ChessTier.type.plate.copy(color = color, fontSize = 11.sp), textAlign = align)

@Composable
internal fun BodyText(text: String, modifier: Modifier = Modifier, size: Int = 17, italic: Boolean = false, align: TextAlign? = null, color: Color = ChessTier.colors.ink) =
    Text(
        text, modifier, textAlign = align,
        style = ChessTier.type.speech.copy(color = color, fontSize = size.sp, lineHeight = (size + 5).sp, fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal),
    )

@Composable
internal fun Divider() = Box(Modifier.fillMaxWidth().height(BORDER).background(ChessTier.colors.ink))

/** Header of the design: back chevron, centered caps label, no bottom bar. */
@Composable
internal fun TrainingHeader(label: String, onBack: () -> Unit, backLabel: String) {
    Box(Modifier.fillMaxWidth().height(48.dp)) {
        Box(
            Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = backLabel, onClick = onBack),
            contentAlignment = Alignment.CenterStart,
        ) { LineIcon(LineIconKind.Back, ChessTier.colors.ink, size = 22.dp, modifier = Modifier.padding(start = 12.dp)) }
        Text(label.uppercase(), Modifier.align(Alignment.Center), style = ChessTier.type.plate.copy(color = ChessTier.colors.ink, fontSize = 12.sp))
    }
}

/** Progress marker: done = filled ink, current = accent (a bit larger), to do = hollow. */
@Composable
internal fun ProgressDots(done: Int, total: Int, modifier: Modifier = Modifier) {
    val c = ChessTier.colors
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = if (total <= FEW_DOTS) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { i ->
            val current = i == done
            val size = if (current) 20.dp else 14.dp
            Box(
                Modifier.size(size).then(
                    when {
                        i < done -> Modifier.background(c.ink, CircleShape)
                        current -> Modifier.background(c.accent, CircleShape).border(BORDER, c.ink, CircleShape)
                        else -> Modifier.border(BORDER, c.ink, CircleShape)
                    },
                ),
            )
        }
    }
}

private const val FEW_DOTS = 4

/** True when the system asks for less motion (#486); the app root provides the real value (see #478's `LocalReduceMotion`). */
val LocalTrainingReduceMotion = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Board with the 2 dp ink frame of the design; arrows come from the training (green line move, red move played). */
@Composable
internal fun TrainingBoard(
    fen: String, white: Boolean, arrows: List<TrainingArrow>, interaction: BoardInteraction?, modifier: Modifier = Modifier,
    lastMove: Pair<String, String>? = null,
) {
    Box(modifier.border(BORDER, ChessTier.colors.ink)) {
        ChessBoardView(
            placement = fen.substringBefore(' '),
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = BoardOrientation.Normal, highlight = lastMove?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
            arrows = arrows.map { BoardArrow(it.from, it.to, if (it.kind == TrainingArrowKind.RIGHT) ArrowStyle.LINE_RIGHT else ArrowStyle.LINE_WRONG) },
            modifier = Modifier.fillMaxWidth().aspectRatio(1f), interaction = interaction,
        )
    }
}

/** Instruction strip: a dot and one line of text in a 2 dp frame. */
@Composable
internal fun InstructionStrip(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(ChessTier.colors.bubble).border(BORDER, ChessTier.colors.ink).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(10.dp).background(ChessTier.colors.good, CircleShape))
        Text(text, style = ChessTier.type.action.copy(color = ChessTier.colors.ink, fontSize = 15.sp))
    }
}

/** One of the three small piles ("No monte" / "Voltam logo" / "Na cabeça"): stacked card with a coloured dot and the count. */
@Composable
internal fun PileCounter(count: Int, label: String, dot: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HardCard(Modifier.fillMaxWidth(), stack = 2) {
            Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 28.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.align(Alignment.TopStart).size(8.dp).background(dot, CircleShape))
                Text(count.toString(), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 28.sp, lineHeight = 30.sp))
            }
        }
        Overline(label, color = ChessTier.colors.ink)
    }
}

/** Confetti of diamonds at the top of the end screen (fixed layout, no animation). */
@Composable
internal fun DiamondConfetti(modifier: Modifier = Modifier) {
    val c = ChessTier.colors
    val gold = Color(0xFFE8A838)
    val colors = listOf(c.accent, c.good, c.ink, gold)
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        CONFETTI.forEachIndexed { i, (x, y, s) ->
            val color = colors[i % colors.size]
            val side = s.dp.toPx()
            val center = Offset(size.width * x, size.height * y)
            rotate(45f, center) {
                val topLeft = Offset(center.x - side / 2, center.y - side / 2)
                if (i % 3 == 0) drawRect(color, topLeft, Size(side, side), style = Stroke(1.5.dp.toPx()))
                else drawRect(color, topLeft, Size(side, side))
            }
        }
    }
}

/** x and y as fractions of the area, side in dp. */
private val CONFETTI = listOf(
    Triple(0.08f, 0.55f, 10f), Triple(0.14f, 0.25f, 9f), Triple(0.22f, 0.7f, 8f), Triple(0.3f, 0.35f, 11f), Triple(0.38f, 0.15f, 8f),
    Triple(0.45f, 0.5f, 7f), Triple(0.52f, 0.1f, 9f), Triple(0.6f, 0.45f, 10f), Triple(0.68f, 0.2f, 8f), Triple(0.74f, 0.6f, 9f),
    Triple(0.8f, 0.3f, 11f), Triple(0.86f, 0.12f, 8f), Triple(0.92f, 0.5f, 10f), Triple(0.97f, 0.28f, 8f),
)

@Composable
internal fun EloProgressBar(before: Float, gain: Float, modifier: Modifier = Modifier) {
    val c = ChessTier.colors
    Row(modifier.fillMaxWidth().height(14.dp).border(BORDER, c.ink)) {
        if (before > 0f) Box(Modifier.weight(before).fillMaxHeight().background(c.ink))
        if (gain > 0f) Box(Modifier.weight(gain).fillMaxHeight().background(c.good))
        val rest = 1f - before - gain
        if (rest > 0f) Box(Modifier.weight(rest).fillMaxHeight())
    }
}

