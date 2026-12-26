package app.chesstier.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.ceil
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.chesstier.chess.NotationKind
import app.chesstier.chess.NotationParser
import app.chesstier.chess.NotationSpan
import app.chesstier.coach.writer.ParsedSpeech
import app.chesstier.coach.writer.TermSpan
import app.chesstier.coach.writer.parseTermMarks
import app.chesstier.speech.SpeechCue
import app.chesstier.speech.cleanForSpeech
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.hairline

/** Which side of the bubble the tail points to (where the portrait is). */
enum class TailSide { Start, End }

/** Max visible lines of the text; longer text scrolls inside the bubble (the coach area has a fixed height, #647). Null = grows freely. */
val LocalBubbleLines = compositionLocalOf<Int?> { null }

private val TAIL_WIDTH = 14.dp
private val TAIL_HEIGHT = 12.dp
private val TAIL_Y = 20.dp

/** Stateless bubble: shows [text] as given. [hasMore] draws the "▼" marker. */
@Composable
fun SpeechBubble(
    text: String,
    hasMore: Boolean,
    modifier: Modifier = Modifier,
    tailSide: TailSide = TailSide.Start,
    onTap: () -> Unit = {},
) = SpeechBubble(rememberNotation(text), hasMore, modifier, tailSide, onTap)

/**
 * Same bubble with styled text (clickable glossary terms).
 * [reserve] (#805): the whole line being typed. The bubble measures it (invisible) and takes its final height from the first frame,
 * so the typing never grows the bubble and never scrolls it: the start of the phrase stays in view.
 */
@Composable
fun SpeechBubble(
    text: AnnotatedString,
    hasMore: Boolean,
    modifier: Modifier = Modifier,
    tailSide: TailSide = TailSide.Start,
    onTap: () -> Unit = {},
    reserve: AnnotatedString? = null,
) {
    val colors = ChessTier.colors
    val start = if (tailSide == TailSide.Start) TAIL_WIDTH else 0.dp
    val end = if (tailSide == TailSide.End) TAIL_WIDTH else 0.dp
    Box(modifier.fillMaxWidth().padding(start = start, end = end)) {
        Canvas(Modifier.matchParentSize()) {
            val tailW = TAIL_WIDTH.toPx()
            val half = TAIL_HEIGHT.toPx() / 2
            val line = HAIRLINE_WIDTH.toPx()
            val y = TAIL_Y.toPx()
            val edge = if (tailSide == TailSide.Start) 0f else size.width
            val tip = if (tailSide == TailSide.Start) -tailW else size.width + tailW
            val outline = Path().apply { moveTo(edge, y - half); lineTo(tip, y); lineTo(edge, y + half) }
            drawPath(Path().apply { addPath(outline); close() }, colors.bubble)
            drawPath(outline, colors.ink, style = Stroke(line))
            // Hides the bubble border where the tail joins it.
            drawLine(colors.bubble, Offset(edge, y - half + line), Offset(edge, y + half - line), strokeWidth = line * 1.5f)
        }
        Box(
            Modifier.fillMaxWidth().testTag("speech-bubble").background(colors.bubble).hairline(colors.ink)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            val lines = LocalBubbleLines.current
            val scroll = rememberScrollState()
            val style = ChessTier.type.speech
            // AC-LAY-01: the window is as tall as the first [lines] lines AS RENDERED (notation, big fonts), never `lineHeight × lines`.
            // When the parent leaves less room than that, the window shrinks to whole lines: no line is ever left half cut at the top.
            var bottoms by remember { mutableStateOf<List<Int>>(emptyList()) }
            // The text grows while it is typed (and the voice speaks): keep the last line in view. A text that appears whole starts at its first line.
            var shown by remember { mutableStateOf(text.length) }
            LaunchedEffect(text.length, scroll.maxValue) {
                if (lines != null && reserve == null && text.length > shown) scroll.scrollTo(scroll.maxValue)
                shown = text.length
            }
            // The scroll lives on the wrapper: the Text inside keeps its whole height, so no line of it is cut by its own box.
            Box(
                (if (lines != null) Modifier.wholeLines(bottoms, lines).verticalScroll(scroll).testTag("bubble-text") else Modifier)
                    .padding(end = if (hasMore) 20.dp else 0.dp),
            ) {
                // The window is measured on the whole phrase when it is known (#805); the typed text sits on top of it, from the first line.
                val measured = reserve ?: text
                val measure: (androidx.compose.ui.text.TextLayoutResult) -> Unit = { r ->
                    if (lines != null) bottoms = (0 until minOf(r.lineCount, lines + 1)).map { ceil(r.getLineBottom(it)).toInt() }.takeIf { r.lineCount > lines } ?: emptyList()
                }
                if (reserve != null) {
                    Text(reserve, style = style, color = colors.ink, modifier = Modifier.alpha(0f).clearAndSetSemantics { }, onTextLayout = measure)
                    Text(text, style = style, color = colors.ink)
                } else {
                    Text(measured, style = style, color = colors.ink, onTextLayout = measure)
                }
            }
            if (hasMore) {
                Text("▼", style = style, color = colors.ink, modifier = Modifier.align(Alignment.BottomEnd))
            }
        }
    }
}

/** Notation tokens of [plain] that are already typed after [revealed] characters; unfinished ones wait. */
internal fun visibleNotationSpans(plain: String, revealed: Int): List<NotationSpan> =
    NotationParser.parse(plain).filter { it.end <= revealed }

/** The marked terms that are already (at least partly) typed after [revealed] characters, clipped to what is visible. */
internal fun visibleTermSpans(parsed: ParsedSpeech, revealed: Int): List<TermSpan> =
    parsed.spans.filter { it.start < revealed }.map { it.copy(end = minOf(it.end, revealed)) }

/**
 * Bubble that types [pages] over time; tap completes the page, a second tap advances.
 * Pages may carry `[[term]]` marks: they are underlined and, with [onTermClick], open the glossary.
 * Once everything is typed, a tap calls [onFinishedTap].
 */
@Composable
fun TypingSpeechBubble(
    pages: List<String>,
    modifier: Modifier = Modifier,
    tailSide: TailSide = TailSide.Start,
    charsPerSecond: Int = TypewriterState.DEFAULT_CHARS_PER_SECOND,
    onTermClick: ((String) -> Unit)? = null,
    onFinishedTap: () -> Unit = {},
    /** Tap on a move or square written in the text (as written, e.g. "Bxf7+" or "f7"). */
    onMove: ((String) -> Unit)? = null,
    /** The recorded line being played: while it matches the page, the words appear when they are spoken. */
    cue: SpeechCue? = null,
    /** Accessibility: the whole page at once, no typing and no sync with the voice. */
    showAllAtOnce: Boolean = false,
    /** True while something covers the bubble (a dialog): nothing is typed or revealed by the voice until it goes away. */
    paused: Boolean = false,
    /** AC-PAR-12: page read, kept by the caller above a layout that may rebuild the bubble elsewhere. Null: the bubble keeps it. */
    page: Int? = null,
    onPageChange: ((Int) -> Unit)? = null,
) {
    val parsed = remember(pages) { pages.map(::parseTermMarks) }
    // AC-PAR-12: the page being read survives a recreation (rotation, font change); it comes back whole, not typed again.
    var ownPage by rememberSaveable(pages) { mutableStateOf(0) }
    val savedPage = page ?: ownPage
    var state by remember(pages) {
        val plain = parsed.map { it.plain }
        val page = savedPage.coerceIn(plain.indices)
        mutableStateOf(TypewriterState(plain, page, if (page > 0) plain[page].length else 0).let { if (showAllAtOnce) it.tap() else it })
    }
    SideEffect { if (onPageChange != null) onPageChange(state.page) else ownPage = state.page }
    // The sync follows the audio only if the cue is this page's line and has timings; otherwise normal typing.
    val synced = cue?.takeIf { !paused && !showAllAtOnce && it.alignment != null && cleanForSpeech(pages[state.page]) == it.text }
    LaunchedEffect(showAllAtOnce) { if (showAllAtOnce) state = state.tap() }
    // The frame loops stop when the page is complete (and start again on the next page): a loop that never ends keeps the UI busy.
    val pageDone = state.isPageComplete
    LaunchedEffect(pages, charsPerSecond, synced == null, state.page, pageDone, paused) {
        if (synced != null || showAllAtOnce || pageDone || paused) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameMillis { now ->
                if (last != 0L) state = state.advance(now - last, charsPerSecond)
                last = now
            }
        }
    }
    var wasSynced by remember(pages) { mutableStateOf(false) }
    // The page was completed by a tap: the late voice (audio that arrived after the text) leaves it alone.
    var tapped by remember(pages, state.page) { mutableStateOf(false) }
    LaunchedEffect(synced, state.page) {
        val alignment = synced?.alignment
        if (alignment == null) {
            // The voice ended (or was cut): never leave the page half written.
            if (wasSynced && !state.isPageComplete) state = state.tap()
            wasSynced = false
            return@LaunchedEffect
        }
        wasSynced = true
        if (state.isPageComplete && tapped) return@LaunchedEffect
        // Voice that arrives after the text was typed: the words follow it again from the start.
        var startMs = -1L
        // The loop ends when the page is fully written (#778): the cue stays on after the audio ends, and a loop that never
        // ends re-tokenizes the text every frame, forever, on a bubble nobody is touching.
        var done = false
        while (!done) {
            withFrameMillis { now ->
                if (startMs < 0) startMs = now
                // A tap that completed the page wins over the clock.
                if (!tapped) state = state.revealTo(alignment.revealedChars(state.currentText, now - startMs))
                done = tapped || state.isPageComplete
            }
        }
    }
    val linkStyle = TextLinkStyles(
        SpanStyle(color = ChessTier.colors.accent, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium),
    )
    val handler by rememberUpdatedState(onTermClick)
    val moveHandler by rememberUpdatedState(onMove)
    val notationStyle = notationSpanStyle()
    // [full] true: the whole page, styled but with no links (it is only measured, never touched).
    fun styled(full: Boolean) = buildAnnotatedString {
        val revealed = if (full) state.currentText.length else state.revealedChars
        append(if (full) state.currentText else state.visibleText)
        // Notation is found on the whole page so a half-typed "Cf" is not styled and then restyled.
        for (n in visibleNotationSpans(parsed[state.page].plain, revealed)) {
            if (!full && n.kind == NotationKind.Move && moveHandler != null) {
                addLink(LinkAnnotation.Clickable(n.text, TextLinkStyles(notationStyle)) { moveHandler?.invoke(n.text) }, n.start, n.end)
            } else {
                addStyle(notationStyle, n.start, n.end)
            }
        }
        for (span in visibleTermSpans(parsed[state.page], revealed)) {
            if (!full && handler != null) {
                addLink(LinkAnnotation.Clickable(span.term, linkStyle) { handler?.invoke(span.term) }, span.start, span.end)
            } else {
                addStyle(linkStyle.style!!, span.start, span.end)
            }
        }
    }
    val text = styled(full = false)
    SpeechBubble(text, state.hasMore, modifier, tailSide, reserve = styled(full = true), onTap = { if (state.isFinished) onFinishedTap() else { if (!state.isPageComplete) tapped = true; state = state.tap() } })
}

/** Caps the height at the bottom of line [lines] and, if the parent allows less, at the last whole line that fits ([bottoms] = bottom of each line). */
private fun Modifier.wholeLines(bottoms: List<Int>, lines: Int): Modifier = layout { measurable, constraints ->
    val cap = if (bottoms.size >= lines) bottoms[lines - 1] else UNBOUNDED_BUBBLE_HEIGHT
    // A parent with no height limit (a screen that scrolls) must not reach the verticalScroll below as "infinite": that is disallowed.
    val room = minOf(cap, if (constraints.hasBoundedHeight) constraints.maxHeight else UNBOUNDED_BUBBLE_HEIGHT)
    val height = if (room == UNBOUNDED_BUBBLE_HEIGHT) room else bottoms.lastOrNull { it <= room } ?: room
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = height))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Finite stand-in for "no limit" (65 536 px, the most a Constraints can carry next to a width): the scroll container needs a bounded height, and a bubble never gets near it. */
private const val UNBOUNDED_BUBBLE_HEIGHT = 1 shl 16
