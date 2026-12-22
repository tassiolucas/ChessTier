package app.chesstier.ui

import androidx.compose.animation.core.Animatable
import app.chesstier.game.SlideDiagnostics
import app.chesstier.platform.logInfo
import kotlin.time.TimeSource
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.MoveHighlight
import app.chesstier.board.BoardPalette
import app.chesstier.board.MarkColor
import app.chesstier.journey.SquareColors
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.clipPath
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.rotatePlacement180
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.cos
import kotlin.math.sin

/**
 * Como o jogador mexe as peças na tela (modo sem Chessnut).
 * @param canPick a peça nesta casa pode ser pega agora?
 * @param targetsFrom destinos legais a partir de uma casa
 * @param onMove lance escolhido (de, para)
 */
class BoardInteraction(
    val canPick: (String) -> Boolean,
    val targetsFrom: (String) -> Set<String>,
    val onMove: (from: String, to: String) -> Unit,
) {
    /** Optional: toque ou soltura numa casa que a peça escolhida não alcança. */
    var onMiss: ((to: String) -> Unit)? = null
}

private data class Drag(val from: String, val piece: Char, val pos: Offset, val moved: Boolean = false)
internal data class Slide(val piece: Char, val from: String, val to: String)
internal data class Fade(val piece: Char, val square: String)
/** What moved between two positions; compared by identity so each new position gets its own animation. */
private class SlidePlan(val slides: List<Slide>, val fades: List<Fade>)
private class Ref<T>(var value: T)

/**
 * Where a move dropped by hand landed (#589): a board that replaces this one (the screen changes right after the move)
 * reads it, so the piece that was dragged to its square does not slide again from the origin.
 */
class DropMemo { var move: Pair<String, String>? = null }

/** Test hook (#589): called with each slide a board starts, so a test can prove the move glides from its origin to its destination. */
internal val LocalSlideProbe = androidx.compose.runtime.compositionLocalOf<((String, String, Char) -> Unit)?> { null }

/**
 * Test hook (AC-TRE-03): called on each frame the board draws a sliding piece, with the piece, its origin, its destination and the
 * progress `t` (0 = on the origin, 1 = on the destination) the piece is drawn at. A test that steps the test clock frame by frame
 * reads the intermediate positions from it, with no real time involved.
 */
internal val LocalSlideFrameProbe = androidx.compose.runtime.compositionLocalOf<((Char, String, String, Float) -> Unit)?> { null }

private const val LIFT_SCALE = 0.42f
private const val LIFT_UP = 0.62f
private const val HINT_SQUARE_ALPHA = 0.5f

/**
 * Tabuleiro "papel impresso" com movimento suave:
 * - segurar e arrastar: a peça levanta, cresce e fica acima do dedo, com halo sob o dedo;
 * - soltar fora de um destino legal: volta para a origem com mola;
 * - lances que chegam de fora (oponente, toque, Chessnut): a peça desliza até o destino;
 * - capturas somem com fade; destaques entram com fade.
 */
@Composable
fun ChessBoardView(
    placement: String?,
    userColor: PlayerColor?,
    orientation: BoardOrientation?,
    highlight: MoveHighlight?,
    modifier: Modifier = Modifier,
    checkSquare: String? = null,
    hintArrow: Pair<String, String>? = null,
    /** Square of the piece a hint points at (#619): tinted and outlined under the piece. */
    hintSquare: String? = null,
    interaction: BoardInteraction? = null,
    /** Setas de ensino (ameaça em vermelho, ideia/dica mais suaves), com entrada em fade. */
    arrows: List<app.chesstier.coach.director.BoardArrow> = emptyList(),
    /** Casas a corrigir no Chessnut durante a arrumação (referencial do jogo), marcadas como os LEDs. */
    arrangeMarks: Set<String> = emptySet(),
    /** Casas apontadas por um toque na notação do texto: piscam em azul, cor que nenhum outro sinal usa. */
    flashSquares: Set<String> = emptySet(),
    /** Answer mode (e.g. "where is the threat?"): a tap on any square reports it; moves are off. */
    onSquareTap: ((String) -> Unit)? = null,
    /** Destination square of the solving move (#478): DS success tint, outline and ✓; the pulse is skipped on "reduce motion". */
    solvedSquare: String? = null,
    /** Lesson drawings (tints, dots, stars, value badges) of lição 1 (#477); empty everywhere else. */
    marks: List<BoardMark> = emptyList(),
    /** Placement before this board's first position (#589): the screen that holds the board was replaced by the move itself, and this move glides in like the opponent's. */
    enterFrom: String? = null,
    /** Shared with the board this one replaces; see [DropMemo]. */
    dropMemo: DropMemo? = null,
) {
    val gamePlacement = remember(placement, orientation) {
        placement?.let { if (orientation == BoardOrientation.Rotated) rotatePlacement180(it) else it }
    }
    val grid = remember(gamePlacement) { gamePlacement?.let(::parseGrid) }
    val flip = userColor == PlayerColor.BLACK
    val style = LocalChessStyle.current
    val theme = style.board
    val pieceSet = style.pieces
    val feedbackGood = ChessTier.colors.good
    val feedbackBad = ChessTier.colors.bad
    val night = ChessTier.colors === NightColors
    // Highlight tokens of this board, each at 3:1 on both squares (#529).
    val palette = remember(theme.light, theme.dark, night) {
        BoardPalette.build(SquareColors(theme.light.toArgb().toLong() and 0xFFFFFFFFL, theme.dark.toArgb().toLong() and 0xFFFFFFFFL), night)
    }
    // Lesson marks sit on the board squares, not on the page: ink and badge follow the board, so they read at night too (#527).
    val markInk = BoardFeedback.coordinateInk(theme.light)
    val markBadge = if (markInk.luminance() < 0.5f) theme.light else theme.dark
    val textMeasurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()

    // --- Estado de interação e animação -------------------------------------------------
    var selected by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableStateOf<Drag?>(null) }
    val lift = remember { Animatable(0f) }
    var returning by remember { mutableStateOf<Pair<Char, String>?>(null) }
    val returnPos = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val slideMs = LocalSlideMs.current
    val slideProbe = LocalSlideProbe.current
    val slideFrameProbe = LocalSlideFrameProbe.current
    val slideProgress = remember { Animatable(1f) }
    val previousGrid = remember { Ref<List<List<Char?>>?>(enterFrom?.let(::parseGrid)) }
    val memo = remember { dropMemo ?: DropMemo() } // the memo of the first composition lasts: swapping it would lose a drop in flight
    val highlightAlpha = remember { Animatable(0f) }
    val arrowsProgress = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val reduceMotion = LocalReduceMotion.current
    val reduceMotionNow = LocalReduceMotionNow.current
    val solvedStrength = remember { Animatable(0f) }
    LaunchedEffect(solvedSquare, reduceMotion) {
        solvedStrength.snapTo(0f)
        if (solvedSquare != null) {
            if (reduceMotion) solvedStrength.snapTo(1f) else solvedStrength.animateTo(1f, tween(SOLVED_MS))
        }
    }
    LaunchedEffect(flashSquares) {
        flash.snapTo(0f)
        if (flashSquares.isNotEmpty()) repeat(FLASH_PULSES) {
            flash.animateTo(1f, tween(FLASH_HALF_MS))
            flash.animateTo(0.35f, tween(FLASH_HALF_MS))
        }
    }
    // #924: como o deslize (#358), highlight e setas só seguem o progresso depois que a animação DELES começou; o efeito roda depois do
    // primeiro quadro, que senão desenharia o valor final da animação anterior (piscada ao mudar o lance).
    var arrowsStarted by remember { mutableStateOf<List<app.chesstier.coach.director.BoardArrow>?>(null) }
    var highlightStarted by remember { mutableStateOf<MoveHighlight?>(null) }
    LaunchedEffect(arrows) {
        arrowsProgress.snapTo(0f)
        arrowsStarted = arrows
        if (arrows.isNotEmpty()) arrowsProgress.animateTo(1f, tween(450))
    }

    val currentGrid by rememberUpdatedState(grid)
    val currentInteraction by rememberUpdatedState(interaction)
    val currentSquareTap by rememberUpdatedState(onSquareTap)

    fun pieceAt(g: List<List<Char?>>?, sq: String): Char? =
        g?.getOrNull(8 - sq[1].digitToInt())?.getOrNull(sq[0] - 'a')

    // Nova posição: descobre, já na composição, quais peças andaram. Assim o primeiro quadro da
    // posição nova já desenha a peça na origem e ela desliza (sem "teletransporte", #358).
    val plan = remember(gamePlacement) {
        val before = previousGrid.value
        val after = grid
        previousGrid.value = after
        val skip = memo.move
        memo.move = null
        if (before == null || after == null) return@remember null
        val (moved, captured) = diffMoves(before, after)
        val toAnimate = moved.filterNot { skip != null && it.from == skip.first && it.to == skip.second }
        if (toAnimate.isEmpty() && captured.isEmpty()) null else SlidePlan(toAnimate, captured)
    }
    var started by remember { mutableStateOf<SlidePlan?>(null) }
    var finished by remember { mutableStateOf<SlidePlan?>(null) }
    LaunchedEffect(gamePlacement) {
        selected = null
    }
    LaunchedEffect(plan) {
        if (plan == null) return@LaunchedEffect
        slideProgress.snapTo(0f)
        started = plan
        slideProbe?.let { probe -> plan.slides.forEach { probe(it.from, it.to, it.piece) } }
        if (slideDiagnosticsEnabled) {
            val systemReduced = reduceMotionNow()
            logInfo(SlideDiagnostics.startLine(slideMs, systemReduced, reduceMotion, plan.slides.size), SlideDiagnostics.TAG)
            val began = TimeSource.Monotonic.markNow()
            var frames = 0
            slideProgress.animateTo(1f, tween(slideMs, easing = FastOutSlowInEasing)) { frames++ }
            logInfo(SlideDiagnostics.line(slideMs, systemReduced, reduceMotion, plan.slides.size, began.elapsedNow().inWholeMilliseconds, frames), SlideDiagnostics.TAG)
        } else {
            slideProgress.animateTo(1f, tween(slideMs, easing = FastOutSlowInEasing))
        }
        finished = plan
    }
    val activePlan = plan?.takeIf { it !== finished }
    val slides = activePlan?.slides.orEmpty()
    val fades = activePlan?.fades.orEmpty()
    LaunchedEffect(highlight) {
        highlightAlpha.snapTo(0f)
        highlightStarted = highlight
        highlightAlpha.animateTo(1f, tween(220))
    }

    fun squareAt(col: Int, row: Int): String {
        val file = if (flip) 7 - col else col
        val rank = if (flip) row + 1 else 8 - row
        return "${'a' + file}$rank"
    }

    val targets: Set<String> = remember(selected, grid, interaction) {
        val from = selected ?: return@remember emptySet()
        interaction?.targetsFrom?.invoke(from) ?: emptySet()
    }

    BoxWithConstraints(modifier.reportBoardBounds()) {
        val side = maxWidth
        Canvas(
            Modifier
                .size(side)
                // Fundo do tema (casas + padrão), calculado uma vez e reaproveitado a cada quadro.
                .drawWithCache {
                    val cell = size.width / 8f
                    val dots = patternPoints(theme, cell)
                    onDrawBehind {
                        drawRect(theme.light)
                        for (r in 0 until 8) for (c in 0 until 8) {
                            if ((r + c) % 2 == 1) {
                                drawRect(theme.dark, Offset(c * cell, r * cell), Size(cell, cell))
                            }
                        }
                        if (dots.isNotEmpty()) {
                            val dotSize = when (theme.pattern) {
                                SquarePattern.Halftone -> cell * 0.55f / theme.patternDensity
                                else -> cell * 0.32f / theme.patternDensity
                            }
                            drawPoints(dots, PointMode.Points, theme.patternInk, strokeWidth = dotSize, cap = StrokeCap.Round)
                        }
                    }
                }
                .drawWithContent {
                    drawContent()
                    val w = 1.dp.toPx()
                    when (theme.frame) {
                        FrameStyle.None -> {}
                        FrameStyle.Single -> drawRect(
                            theme.frameColor,
                            topLeft = Offset(w, w),
                            size = Size(size.width - 2 * w, size.height - 2 * w),
                            style = Stroke(2 * w),
                        )
                        FrameStyle.DoubleRule -> {
                            // Diagrama impresso: fio grosso junto às casas, fio fino por fora.
                            drawRect(theme.frameColor, style = Stroke(w * 2.2f))
                            drawRect(
                                theme.frameColor,
                                topLeft = Offset(-w * 4f, -w * 4f),
                                size = Size(size.width + w * 8f, size.height + w * 8f),
                                style = Stroke(w * 0.8f),
                            )
                        }
                    }
                }
                .then(
                    if (onSquareTap != null) {
                        Modifier.pointerInput(flip) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val cell = size.width / 8f
                                if (waitForUpOrCancellationCompat()) {
                                    currentSquareTap?.invoke(
                                        squareAt((down.position.x / cell).toInt().coerceIn(0, 7), (down.position.y / cell).toInt().coerceIn(0, 7)),
                                    )
                                }
                            }
                        }
                    } else if (interaction == null) {
                        Modifier
                    } else {
                        Modifier.pointerInput(flip) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val cell = size.width / 8f
                                fun sqAt(p: Offset) = squareAt(
                                    (p.x / cell).toInt().coerceIn(0, 7),
                                    (p.y / cell).toInt().coerceIn(0, 7),
                                )
                                val ia = currentInteraction ?: return@awaitEachGesture
                                val sq = sqAt(down.position)
                                val piece = pieceAt(currentGrid, sq)
                                val wasSelected = selected

                                if (piece == null || !ia.canPick(sq)) {
                                    // Toque num destino com uma peça já selecionada.
                                    val up = waitForUpOrCancellationCompat()
                                    val from = wasSelected
                                    if (up && from != null && sq in ia.targetsFrom(from)) {
                                        selected = null
                                        ia.onMove(from, sq)
                                    } else {
                                        selected = null
                                        if (up && from != null) ia.onMiss?.invoke(sq)
                                    }
                                    return@awaitEachGesture
                                }

                                // Pegou uma peça: levanta na hora.
                                down.consume()
                                selected = sq
                                drag = Drag(sq, piece, down.position)
                                scope.launch {
                                    lift.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
                                }
                                val slop = viewConfiguration.touchSlop
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val moved = drag?.moved == true ||
                                        (change.position - down.position).getDistance() > slop
                                    drag = drag?.copy(pos = change.position, moved = moved)
                                    change.consume()
                                }
                                val d = drag ?: return@awaitEachGesture
                                val dropSq = sqAt(d.pos)
                                val legal = ia.targetsFrom(sq)
                                when {
                                    d.moved && dropSq in legal -> {
                                        // Soltou num destino legal: fica onde caiu (sem deslize).
                                        memo.move = sq to dropSq
                                        drag = null
                                        selected = null
                                        ia.onMove(sq, dropSq)
                                    }
                                    d.moved -> {
                                        // Soltou fora: volta para a origem com mola.
                                        drag = null
                                        selected = null
                                        if (dropSq != sq) ia.onMiss?.invoke(dropSq)
                                        returning = d.piece to sq
                                        scope.launch {
                                            val (col, row) = screenOf(sq, flip)
                                            val home = Offset(col * cell + cell / 2, row * cell + cell / 2)
                                            returnPos.snapTo(d.pos - Offset(0f, cell * LIFT_UP))
                                            returnPos.animateTo(home, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                                            returning = null
                                        }
                                    }
                                    else -> {
                                        // Só tocou: mantém selecionada (toque-e-toque), ou desmarca no 2º toque.
                                        drag = null
                                        if (wasSelected == sq) selected = null
                                    }
                                }
                                scope.launch { lift.animateTo(0f, tween(120)) }
                            }
                        }
                    },
                ),
        ) {
            val cell = size.width / 8f
            fun center(sq: String): Offset {
                val (c, r) = screenOf(sq, flip)
                return Offset(c * cell + cell / 2, r * cell + cell / 2)
            }
            fun lightSquare(c: Int, r: Int) = (r + c) % 2 == 0
            fun outline(sq: String, mark: MarkColor, dashed: Boolean = false) {
                val (c, r) = screenOf(sq, flip)
                outlineSquare(c, r, cell, mark.on(lightSquare(c, r)).toComposeColor(), dashed)
            }
            fun tint(sq: String, color: Color) {
                val (c, r) = screenOf(sq, flip)
                drawRect(color, Offset(c * cell, r * cell), Size(cell, cell))
            }
            fun tint(sq: String, mark: MarkColor, alpha: Float = 1f) {
                val (c, r) = screenOf(sq, flip)
                drawRect(mark.on(lightSquare(c, r)).toComposeColor().copy(alpha = alpha), Offset(c * cell, r * cell), Size(cell, cell))
            }
            /** Runs [body] once per square colour, clipped to the squares of that colour, so a mark that crosses both stays at 3:1 on each. */
            fun perSquareKind(body: (lightSquare: Boolean) -> Unit) {
                for (light in listOf(true, false)) {
                    val squares = Path().apply {
                        for (c in 0 until 8) for (r in 0 until 8) if (lightSquare(c, r) == light) addRect(Rect(c * cell, r * cell, (c + 1) * cell, (r + 1) * cell))
                    }
                    clipPath(squares) { body(light) }
                }
            }

            // Destaques
            highlight?.let { h ->
                val a = animationProgressFor(highlight, highlightStarted, highlightAlpha.value)
                if (h.awaitingBoard) {
                    tint(h.from, theme.awaiting.copy(alpha = theme.awaiting.alpha * a))
                    tint(h.to, theme.awaiting.copy(alpha = theme.awaiting.alpha * a))
                } else {
                    tint(h.from, palette.lastMoveFrom, a)
                    tint(h.to, palette.lastMoveTo, a)
                }
            }
            hintSquare?.let { sq ->
                tint(sq, palette.hintArrow, HINT_SQUARE_ALPHA)
                outline(sq, palette.hintArrow)
            }
            val markCorner: (String) -> Offset = { sq -> screenOf(sq, flip).let { (c, r) -> Offset(c * cell, r * cell) } }
            drawMarksUnder(marks, cell, feedbackGood, BoardFeedback.LastMove, markCorner)
            solvedSquare?.let { sq ->
                val (c, r) = screenOf(sq, flip)
                drawSolvedSquare(c, r, cell, feedbackGood, solvedStrength.value)
            }
            for (sq in flashSquares) {
                tint(sq, BoardFeedback.NotationSquare.copy(alpha = 0.7f * flash.value))
                val (c, r) = screenOf(sq, flip)
                val inset = cell * 0.05f
                drawRect(
                    BoardFeedback.NotationSquare.copy(alpha = flash.value),
                    Offset(c * cell + inset, r * cell + inset),
                    Size(cell - 2 * inset, cell - 2 * inset),
                    style = Stroke(width = cell * 0.08f),
                )
            }
            for (sq in arrangeMarks) {
                tint(sq, theme.awaiting)
                val (c, r) = screenOf(sq, flip)
                val inset = cell * 0.06f
                drawRect(
                    theme.check.copy(alpha = 0.9f),
                    Offset(c * cell + inset, r * cell + inset),
                    Size(cell - 2 * inset, cell - 2 * inset),
                    style = Stroke(width = cell * 0.07f),
                )
            }
            checkSquare?.let { sq ->
                val c = center(sq)
                val (kc, kr) = screenOf(sq, flip)
                drawCircle(
                    Brush.radialGradient(listOf(palette.check.on(lightSquare(kc, kr)).toComposeColor(), Color.Transparent), center = c, radius = cell * 0.72f),
                    radius = cell * 0.72f,
                    center = c,
                )
            }
            val dragging = drag
            val origin = dragging?.from ?: selected
            origin?.let { outline(it, palette.selected) }
            if (dragging != null && dragging.moved) {
                val (c, r) = (dragging.pos.x / cell).toInt().coerceIn(0, 7) to (dragging.pos.y / cell).toInt().coerceIn(0, 7)
                val hover = squareAt(c, r)
                if (hover in targets && hover != dragging.from) outline(hover, palette.selected)
                // Halo sob o dedo
                drawCircle(palette.selected.on(true).toComposeColor().copy(alpha = 0.22f), radius = cell * 1.15f, center = dragging.pos)
            }

            // Coordenadas nos cantos: fileira à esquerda no topo da casa, coluna à direita embaixo.
            val coordSize = (cell * 0.2f).toSp()
            fun inkOn(col: Int, row: Int) = BoardFeedback.coordinateInk(if ((row + col) % 2 == 1) theme.dark else theme.light)
            for (row in 0 until 8) {
                val number = squareAt(0, row).drop(1)
                drawText(textMeasurer, number, Offset(cell * 0.06f, row * cell + cell * 0.03f), TextStyle(color = inkOn(0, row), fontSize = coordSize))
            }
            for (col in 0 until 8) {
                val letter = squareAt(col, 7).take(1)
                val label = textMeasurer.measure(letter, TextStyle(color = inkOn(col, 7), fontSize = coordSize))
                drawText(label, topLeft = Offset((col + 1) * cell - label.size.width - cell * 0.06f, 8 * cell - label.size.height - cell * 0.03f))
            }

            // Peças paradas
            val pieces = grid
            val hidden = buildSet {
                dragging?.let { add(it.from) }
                returning?.let { add(it.second) }
                slides.forEach { add(it.to) }
            }
            if (pieces != null) {
                for (row in 0 until 8) for (col in 0 until 8) {
                    val sq = squareAt(col, row)
                    if (sq in hidden) continue
                    val piece = pieceAt(pieces, sq) ?: continue
                    drawPiece(pieceSet, piece, Offset(col * cell + cell / 2, row * cell + cell / 2), cell)
                }
            }

            // Capturadas somem; peças em movimento deslizam.
            val t = slideProgressFor(activePlan, started, slideProgress.value)
            for (f in fades) drawPiece(pieceSet, f.piece, center(f.square), cell, alpha = 1f - t)
            for (s in slides) {
                val a = center(s.from)
                val b = center(s.to)
                drawPiece(pieceSet, s.piece, Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t), cell)
                slideFrameProbe?.invoke(s.piece, s.from, s.to, t)
            }

            drawMarksOver(marks, cell, feedbackGood, markInk, markBadge, textMeasurer, markCorner)

            // Destinos legais: círculos vazados discretos
            for (tg in targets) {
                val occupied = pieceAt(pieces, tg) != null
                val (tc, tr) = screenOf(tg, flip)
                drawCircle(
                    palette.possibleMoves.on(lightSquare(tc, tr)).toComposeColor(),
                    radius = if (occupied) cell * 0.44f else cell * 0.13f,
                    center = center(tg),
                    style = Stroke(cell * if (occupied) 0.06f else 0.045f),
                )
            }

            hintArrow?.let { (from, to) ->
                outline(from, palette.hintArrow, dashed = true)
                outline(to, palette.hintArrow, dashed = true)
            }
            arrows.forEachIndexed { index, ar ->
                // Desenho progressivo: cada seta cresce da origem ao destino, uma depois da outra.
                val p = ((animationProgressFor(arrows, arrowsStarted, arrowsProgress.value) * arrows.size) - index).coerceIn(0f, 1f)
                if (p > 0f) {
                    val a = center(ar.from)
                    val b = center(ar.to)
                    // Hint / move arrows (#571): one colour for the whole arrow, picked per board theme.
                    val single = when (ar.style) {
                        app.chesstier.coach.director.ArrowStyle.HINT,
                        app.chesstier.coach.director.ArrowStyle.LINE_RIGHT -> palette.moveArrow
                        app.chesstier.coach.director.ArrowStyle.BEST -> palette.bestArrow // theme colour, kept apart from the amber PLAYED arrow (#660)
                        else -> null
                    }
                    val mark = when (ar.style) {
                        app.chesstier.coach.director.ArrowStyle.THREAT -> palette.errorArrow
                        app.chesstier.coach.director.ArrowStyle.HINT -> palette.hintArrow
                        app.chesstier.coach.director.ArrowStyle.IDEA -> palette.lastMoveTo
                        app.chesstier.coach.director.ArrowStyle.PLAYED -> palette.selected
                        app.chesstier.coach.director.ArrowStyle.BEST -> palette.hintArrow
                        app.chesstier.coach.director.ArrowStyle.LINE_RIGHT -> palette.hintArrow
                        app.chesstier.coach.director.ArrowStyle.LINE_WRONG -> palette.errorArrow
                    }
                    val line = ar.style == app.chesstier.coach.director.ArrowStyle.LINE_RIGHT || ar.style == app.chesstier.coach.director.ArrowStyle.LINE_WRONG
                    val width = if (line) TRAINING_ARROW_WIDTH else ARROW_WIDTH
                    if (single != null) arrow(a, b, cell, single.fill.toComposeColor(), width, p, single.outline?.toComposeColor()) // one opaque colour, fade-in is the growth
                    else perSquareKind { light -> arrow(a, b, cell, mark.on(light).toComposeColor().copy(alpha = p), width, p) }
                }
            }

            // Peça voltando para a origem
            returning?.let { (piece, _) -> drawPiece(pieceSet, piece, returnPos.value, cell) }

            // Peça no dedo: maior e acima do dedo
            if (dragging != null) {
                val l = lift.value
                val pos = dragging.pos - Offset(0f, cell * LIFT_UP * l)
                drawPiece(pieceSet, dragging.piece, pos, cell, scale = 1f + LIFT_SCALE * l)
            }
        }
    }
}

/** Espera o dedo subir; true se foi um toque (não cancelado). */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.waitForUpOrCancellationCompat(): Boolean =
    waitForUpOrCancellation() != null

private fun DrawScope.drawPiece(
    pieceSet: PieceSet,
    piece: Char,
    center: Offset,
    cell: Float,
    scale: Float = 1f,
    alpha: Float = 1f,
) {
    val side = cell * scale
    pieceSet.draw(this, piece, Rect(center - Offset(side / 2, side / 2), Size(side, side)), alpha)
}

/** Pontos do padrão das casas escuras (retícula a 45° ou grão irregular). */
private fun patternPoints(theme: BoardTheme, cell: Float): List<Offset> {
    if (theme.pattern == SquarePattern.Solid) return emptyList()
    val n = theme.patternDensity
    val step = cell / n
    val rnd = kotlin.random.Random(42)
    val out = ArrayList<Offset>()
    for (r in 0 until 8) for (c in 0 until 8) {
if ((r + c) % 2 == 0) continue
for (j in 0 until n) for (i in 0 until n) {
    val (x, y) = when (theme.pattern) {
        SquarePattern.Halftone -> {
            val dx = if (j % 2 == 0) step / 2 else 0f
            (c * cell + dx + i * step + step / 4) to (r * cell + step / 2 + j * step)
        }
                else -> (c * cell + (i + rnd.nextFloat()) * step) to (r * cell + (j + rnd.nextFloat()) * step)
            }
            if (x > (c + 1) * cell - step / 4 || y > (r + 1) * cell - step / 4) continue
            out += Offset(x, y)
        }
    }
    return out
}

/**
 * Compara duas posições e deduz quais peças andaram (inclui roque e en passant) e quais
 * foram capturadas. Muitas mudanças (nova partida, posição montada) = sem animação.
 */
internal fun diffMoves(before: List<List<Char?>>, after: List<List<Char?>>): Pair<List<Slide>, List<Fade>> {
    val removed = mutableListOf<Pair<String, Char>>()
    val added = mutableListOf<Pair<String, Char>>()
    for (r in 0 until 8) for (f in 0 until 8) {
        val a = before.getOrNull(r)?.getOrNull(f)
        val b = after.getOrNull(r)?.getOrNull(f)
        if (a == b) continue
        val sq = "${'a' + f}${8 - r}"
        if (a != null) removed += sq to a
        if (b != null) added += sq to b
    }
    if (added.isEmpty() || added.size > 2 || removed.size > 4) return emptyList<Slide>() to emptyList()
    val slides = mutableListOf<Slide>()
    val pool = removed.toMutableList()
    for ((to, piece) in added) {
        // Mesma peça; senão (promoção) um peão da mesma cor.
        val match = pool.filter { it.second == piece && it.first != to }.minByOrNull { dist(it.first, to) }
            ?: pool.filter {
                it.second.lowercaseChar() == 'p' && it.second.isUpperCase() == piece.isUpperCase() && it.first != to
            }.minByOrNull { dist(it.first, to) }
            ?: continue
        pool.remove(match)
        slides += Slide(piece, match.first, to)
    }
    // O que sobrou de "removido" e não andou foi capturado (inclui en passant e a peça que estava no destino).
    val fades = pool.map { Fade(it.second, it.first) }
    return slides to fades
}

/**
 * Progress to draw for [plan]: 0 until the animation of that same plan has started, so the first
 * frame after a move never shows the piece already at its destination (#358).
 */
internal fun slideProgressFor(plan: Any?, started: Any?, value: Float): Float =
    if (plan === started) value else 0f

/** Como [slideProgressFor], para highlight e setas: 0 até a animação do valor atual (por igualdade) ter começado (#924, AC-ANI-08). */
internal fun <T> animationProgressFor(current: T?, started: T?, value: Float): Float =
    if (started != null && current == started) value else 0f

private fun dist(a: String, b: String) = abs(a[0] - b[0]) + abs(a[1] - b[1])

private const val SOLVED_MS = 320

private fun screenOf(square: String, flip: Boolean): Pair<Int, Int> {
    val file = square[0] - 'a'
    val rank = square[1].digitToInt()
    return if (flip) (7 - file) to (rank - 1) else file to (8 - rank)
}

private const val FLASH_PULSES = 3
private const val FLASH_HALF_MS = 280
private fun Long.toComposeColor() = Color(this.toInt())

private const val ARROW_WIDTH = 0.13f
private const val TRAINING_ARROW_WIDTH = 0.19f
private const val ARROW_OUTLINE = 0.025f

/** Knight move (1×2 cells) as the approved "L": long leg first, then the short one. */
internal fun isKnightMove(a: Offset, b: Offset, cell: Float): Boolean {
    val dx = kotlin.math.abs(b.x - a.x) / cell
    val dy = kotlin.math.abs(b.y - a.y) / cell
    return (kotlin.math.abs(dx - 1f) < 0.1f && kotlin.math.abs(dy - 2f) < 0.1f) ||
        (kotlin.math.abs(dx - 2f) < 0.1f && kotlin.math.abs(dy - 1f) < 0.1f)
}

/** Waypoints of the arrow: straight a→b, or a→corner→b for a knight. */
internal fun arrowPath(a: Offset, b: Offset, cell: Float): List<Offset> =
    if (isKnightMove(a, b, cell)) {
        val longVertical = kotlin.math.abs(b.y - a.y) > kotlin.math.abs(b.x - a.x)
        listOf(a, if (longVertical) Offset(a.x, b.y) else Offset(b.x, a.y), b)
    } else listOf(a, b)

/** Draws the arrow grown to [progress] (0..1) of its length; same stroke width for straight and L arrows. */
private fun DrawScope.arrow(a: Offset, b: Offset, cell: Float, color: Color, width: Float = ARROW_WIDTH, progress: Float = 1f, outline: Color? = null) {
    val pts = arrowPath(a, b, cell)
    val lens = pts.zipWithNext { p, q -> hypot(q.x - p.x, q.y - p.y) }
    val drawn = lens.sum() * progress.coerceIn(0f, 1f)
    val head = cell * 0.32f
    // Locate the tip and the direction of the segment it lies on.
    var seg = 0
    var rest = drawn
    while (seg < lens.lastIndex && rest > lens[seg]) { rest -= lens[seg]; seg++ }
    val p0 = pts[seg]; val p1 = pts[seg + 1]
    val t = if (lens[seg] > 0f) (rest / lens[seg]).coerceIn(0f, 1f) else 0f
    val tip = Offset(p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t)
    val angle = atan2(p1.y - p0.y, p1.x - p0.x)
    // Shaft stops inside the head; on an L the stroke follows the corner.
    val shaftLen = (drawn - head * 0.8f).coerceAtLeast(0f)
    val shaft = Path().apply {
        moveTo(a.x, a.y)
        var left = shaftLen
        for (i in lens.indices) {
            val take = minOf(left, lens[i])
            val f = if (lens[i] > 0f) take / lens[i] else 0f
            lineTo(pts[i].x + (pts[i + 1].x - pts[i].x) * f, pts[i].y + (pts[i + 1].y - pts[i].y) * f)
            left -= take
            if (left <= 0f) break
        }
    }
    val edge = cell * ARROW_OUTLINE
    val l = Offset(tip.x - cos(angle - 0.5f) * head, tip.y - sin(angle - 0.5f) * head)
    val r = Offset(tip.x - cos(angle + 0.5f) * head, tip.y - sin(angle + 0.5f) * head)
    val headPath = Path().apply { moveTo(tip.x, tip.y); lineTo(l.x, l.y); lineTo(r.x, r.y); close() }
    // Outline first (shaft and head), then the single fill on top, so the outline never cuts into the fill.
    if (outline != null) {
        drawPath(shaft, outline, style = Stroke(cell * width + 2 * edge, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(headPath, outline, style = Stroke(2 * edge, join = StrokeJoin.Round))
    }
    drawPath(shaft, color, style = Stroke(cell * width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(headPath, color)
}

private fun parseGrid(placement: String): List<List<Char?>> =
    placement.split("/").map { rank ->
        buildList {
            for (symbol in rank) {
                if (symbol.isDigit()) repeat(symbol.digitToInt()) { add(null) } else add(symbol)
            }
        }
    }
