package app.chesstier.academy.training

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import app.chesstier.ui.LocalBoardPortal
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import app.chesstier.MoveHighlight
import app.chesstier.chess.BoardOrientation
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.game.PlayerColor
import app.chesstier.training.session.PileLayers
import app.chesstier.training.session.TrainingArrow
import app.chesstier.training.session.TrainingArrowKind
import androidx.compose.ui.platform.testTag
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.DropMemo
import app.chesstier.ui.ChessTier
import app.chesstier.ui.reportBoardBounds
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.bad
import app.chesstier.ui.good

internal val BORDER = 2.dp
private val SHADOW = 5.dp

/**
 * Card of the design: square corners, 2 dp ink border and a hard shadow. [stack] draws that many cards peeking out behind it;
 * [layers] is the same as a fraction so a pile can grow and shrink with animation (#489).
 */
@Composable
internal fun HardCard(modifier: Modifier = Modifier, shadow: Dp = SHADOW, stack: Int = 0, layers: Float = stack.toFloat(), content: @Composable ColumnScope.() -> Unit) {
    val c = ChessTier.colors
    val reach = if (layers > 0f) STACK_STEP * layers else shadow
    Column(
        modifier.padding(end = reach, bottom = reach)
            .drawBehind {
                if (layers <= 0f) drawRect(c.ink, Offset(shadow.toPx(), shadow.toPx()), size)
                else drawStack(layers, c.bubble, c.ink)
            }
            .background(c.bubble).border(BORDER, c.ink).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

/** The cards behind a front card: [layers] sheets, each [STACK_STEP] further down-right; a new one grows in from the front card. */
internal fun DrawScope.drawStack(layers: Float, fill: Color, line: Color) {
    val step = STACK_STEP.toPx()
    for (i in ceil(layers).toInt() downTo 1) {
        val f = (layers - (i - 1)).coerceIn(0f, 1f)
        drawRect(fill, Offset(step * i * f, step * i * f), size)
        drawRect(line, Offset(step * i * f, step * i * f), size, style = Stroke(BORDER.toPx()))
    }
}

/** [layers] cards drawn behind a front card, as an animated number (snaps when motion is reduced). */
@Composable
internal fun animatedLayers(layers: Int): Float {
    val target = layers.toFloat()
    val animated by animateFloatAsState(target, tween(PILE_MS), label = "pile")
    return if (LocalReduceMotion.current) target else animated
}

internal const val PILE_MS = 350

internal val STACK_STEP = 6.dp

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

/** One cell of a [CellStrip]: a big [value] over a small caps [label]; [valueTag] is the test tag of the value. */
internal class StripCell(val value: String, val label: String, val valueTag: String? = null)

/** Strip of cells of the design (6h): one 2 dp frame, a 2 dp divider between cells, value over label. */
@Composable
internal fun CellStrip(cells: List<StripCell>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).background(ChessTier.colors.bubble).border(2.dp, ChessTier.colors.ink)) {
        cells.forEachIndexed { i, cell ->
            Column(Modifier.weight(1f).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    cell.value, if (cell.valueTag != null) Modifier.testTag(cell.valueTag) else Modifier,
                    style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 22.sp, lineHeight = 24.sp),
                )
                Overline(cell.label, color = ChessTier.colors.ink, align = TextAlign.Center)
            }
            if (i < cells.lastIndex) Box(Modifier.width(2.dp).fillMaxHeight().padding(vertical = 6.dp).background(ChessTier.colors.ink))
        }
    }
}

@Composable
internal fun Divider() = Box(Modifier.fillMaxWidth().height(BORDER).background(ChessTier.colors.ink))

/** Header of the design: back chevron, centered caps label, no bottom bar. */
@Composable
internal fun TrainingHeader(label: String, onBack: () -> Unit, backLabel: String) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Box(
            Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = backLabel, onClick = onBack),
            contentAlignment = Alignment.CenterStart,
        ) { LineIcon(LineIconKind.Back, ChessTier.colors.ink, size = 22.dp, modifier = Modifier.padding(start = 12.dp)) }
        // Clear of the back button (48 dp each side), so a narrow panel or a big font wraps the label instead of going under it (#570).
        Text(label.uppercase(), Modifier.align(Alignment.Center).padding(horizontal = 48.dp, vertical = 8.dp), style = ChessTier.type.plate.copy(color = ChessTier.colors.ink, fontSize = 12.sp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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

/** Test tag of the training board, so a test can drag a piece on it (#589). */
internal const val TRAINING_BOARD_TAG = "training-board"

/** Where the last drag landed, shared by the boards of one training screen so the next board does not slide it again (#589). */
internal val LocalTrainingDrop = androidx.compose.runtime.compositionLocalOf<DropMemo?> { null }

/** Board with the 2 dp ink frame of the design; arrows come from the training (green line move, red move played). */
@Composable
internal fun TrainingBoard(
    fen: String, white: Boolean, arrows: List<TrainingArrow>, interaction: BoardInteraction?, modifier: Modifier = Modifier,
    lastMove: Pair<String, String>? = null, frame: Color = ChessTier.colors.ink,
    /** Position before the student's move when this board replaces the one it was played on (#589). */
    enterFrom: String? = null,
    /** False for the small boards that are not the screen's board (intro, cards waiting behind): they stay in place (#570). */
    portal: Boolean = true,
) {
    val landscape = LocalBoardPortal.current.takeIf { portal }
    if (landscape != null) {
        // Landscape: the board is drawn beside the controls by the BoardColumn; here it only registers and takes no room.
        SideEffect { landscape.content = { m -> TrainingBoardBody(fen, white, arrows, interaction, m, lastMove, frame, enterFrom) } }
        DisposableEffect(landscape) { onDispose { landscape.content = null } }
        return
    }
    TrainingBoardBody(fen, white, arrows, interaction, modifier, lastMove, frame, enterFrom)
}

@Composable
private fun TrainingBoardBody(
    fen: String, white: Boolean, arrows: List<TrainingArrow>, interaction: BoardInteraction?, modifier: Modifier,
    lastMove: Pair<String, String>?, frame: Color, enterFrom: String?,
) {
    val drop = LocalTrainingDrop.current
    Box(modifier.border(BORDER, frame).reportBoardBounds().testTag(TRAINING_BOARD_TAG)) {
        ChessBoardView(
            placement = fen.substringBefore(' '),
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = BoardOrientation.Normal, highlight = lastMove?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
            arrows = arrows.map { BoardArrow(it.from, it.to, if (it.kind == TrainingArrowKind.RIGHT) ArrowStyle.LINE_RIGHT else ArrowStyle.LINE_WRONG) },
            modifier = Modifier.fillMaxWidth().aspectRatio(1f), interaction = interaction,
            enterFrom = enterFrom, dropMemo = drop, // always: on a mistake the board loses its interaction, and a new memo would forget the drop (#589)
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

/**
 * One of the three small piles ("No monte" / "Voltam logo" / "Na cabeça"): one drawn card per counted card up to
 * [PileLayers.MAX]; 0 draws no pile, only an empty slot. The layers grow and shrink as the count changes (#489).
 */
@Composable
internal fun PileCounter(count: Int, label: String, dot: Color, modifier: Modifier = Modifier) {
    val behind = animatedLayers((PileLayers.of(count) - 1).coerceAtLeast(0))
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (count == 0) EmptySlot(Modifier.fillMaxWidth()) { PileNumber(count, dot) }
        else HardCard(Modifier.fillMaxWidth(), layers = behind) { PileNumber(count, dot) }
        Overline(label, color = ChessTier.colors.ink)
    }
}

@Composable
private fun PileNumber(count: Int, dot: Color) = Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 28.dp), contentAlignment = Alignment.Center) {
    Box(Modifier.align(Alignment.TopStart).size(8.dp).background(dot, CircleShape))
    Text(count.toString(), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 28.sp, lineHeight = 30.sp))
}

/** An empty pile: only an outline, no cards. It keeps the height of a card with one layer so nothing jumps. */
@Composable
private fun EmptySlot(modifier: Modifier, content: @Composable () -> Unit) =
    Box(modifier.padding(end = STACK_STEP, bottom = STACK_STEP).border(BORDER, ChessTier.colors.support).padding(16.dp)) { content() }

/**
 * Confetti of diamonds at the top of the end screen. [progress] 0..1 is the fall (1 = settled, also the "reduce motion" picture);
 * [intensity] 2 doubles the pieces and the area (exam day, #487).
 */
@Composable
internal fun DiamondConfetti(modifier: Modifier = Modifier, progress: Float = 1f, intensity: Int = 1) {
    val c = ChessTier.colors
    val gold = Color(0xFFE8A838)
    val colors = listOf(c.accent, c.good, c.ink, gold)
    Canvas(modifier.fillMaxWidth().height((72 * intensity).dp)) {
        val fall = (1f - progress) * size.height * 0.8f
        repeat(intensity) { layer ->
            CONFETTI.forEachIndexed { i, (x, y, s) ->
                val color = colors[(i + layer) % colors.size]
                val side = s.dp.toPx()
                val fx = if (layer == 0) x else (x + 0.5f / CONFETTI.size * (i + 1)).mod(1f)
                val center = Offset(size.width * fx, (size.height / intensity) * (y + layer) - fall * (1f + i % 3 * 0.2f))
                rotate(45f + (1f - progress) * 180f, center) {
                    val topLeft = Offset(center.x - side / 2, center.y - side / 2)
                    if (i % 3 == 0) drawRect(color, topLeft, Size(side, side), style = Stroke(1.5.dp.toPx()), alpha = progress.coerceAtLeast(0.2f))
                    else drawRect(color, topLeft, Size(side, side), alpha = progress.coerceAtLeast(0.2f))
                }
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

