package app.chesstier.ui.match

import app.chesstier.ui.BoardColumn
import app.chesstier.ui.BoardColumnScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.math.ceil
import androidx.compose.ui.platform.testTag
import app.chesstier.ui.kit.LocalBubbleLines
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.game.PlayerColor
import app.chesstier.match.HistoryCursor
import app.chesstier.coach.reaction.Expression
import app.chesstier.match.MatchPose
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.match.MatchUiState
import app.chesstier.resources.Res
import app.chesstier.resources.match_back
import app.chesstier.resources.match_menu
import app.chesstier.resources.match_over
import app.chesstier.resources.match_plate
import app.chesstier.resources.match_pose_thinking
import app.chesstier.resources.match_turn_black
import app.chesstier.resources.match_turn_white
import app.chesstier.resources.match_waiting
import app.chesstier.resources.match_you
import app.chesstier.ui.ChessTier
import app.chesstier.ui.TutorPlaceholder
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.GameClock
import app.chesstier.ui.kit.gameClockHeightPx
import app.chesstier.ui.kit.MoveBar
import app.chesstier.ui.kit.TailSide
import app.chesstier.ui.kit.TypingSpeechBubble
import app.chesstier.ui.kit.dashedBorder
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// HD art is 512×692 (#644; the 80 px transparent top margin was cropped in #692): the box keeps that proportion. The bust is 128 dp tall on every screen where Sarah speaks (#647).
private val PORTRAIT_WIDTH = 95.dp
private val PORTRAIT_HEIGHT = 128.dp
/** Name under the bust: its line height is fixed, so the Sarah area has the same height at any text length. */
private val NAME_SIZE = 18.sp
private val NAME_GAP = 6.dp
/** The bubble shows at most this many lines and scrolls inside (#647). */
private const val BUBBLE_LINES = 4
/** Vertical padding of the bubble box (12 dp top and bottom), the gap to the row under it and that row (chip, 48 dp touch target). */
// Vertical padding (12 dp x 2) + the bubble border (2 x HAIRLINE_WIDTH): all of it is part of the room the 4 lines need.
private val BUBBLE_PADDING = 24.dp + HAIRLINE_WIDTH * 2
private val BUBBLE_GAP = 6.dp
private val UNDER_BUBBLE_ROW = 48.dp
/** Below this width (landscape panel, #647) the bubble goes under the bust, with the whole width. */
private val NARROW_PANEL = 300.dp
private const val FACE_FADE_MS = 160

/**
 * Fixed structure of the match for all 12 floors (redesign 2f/2g): plate, opponent portrait with name,
 * clock and speech bubble, the floor board, the player's line and the move bar. Only [board], the
 * portrait and the speech change from floor to floor. Stateless: everything comes from [state].
 */
@Composable
fun MatchContent(
    state: MatchUiState,
    bubblePages: List<String>,
    cursor: HistoryCursor,
    /** The ply the move bar highlights: it walks toward [cursor] while a jump through the history animates (#773). */
    barPly: Int = cursor.shownPly,
    gameOver: Boolean,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onNavigate: (ply: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Tap on a marked glossary term inside the bubble. */
    onTermClick: ((String) -> Unit)? = null,
    /** Tap on the bubble once it is fully typed: opens the coach history. */
    onBubbleTap: () -> Unit = {},
    /** Tap on a move or square written in the bubble. */
    onNotationTap: ((String) -> Unit)? = null,
    /** The recorded coach line playing now: the bubble reveals its words at the voice's pace (#612). */
    speechCue: app.chesstier.speech.SpeechCue? = null,
    /** Accessibility: show the whole line at once instead of following the voice. */
    showAllAtOnce: Boolean = false,
    /** Slot under the coach bubble, inside the Sarah area (engine notice and silent detail): it never pushes the board (#647). */
    underBubble: @Composable () -> Unit = {},
    aboveBoard: @Composable () -> Unit = {},
    /** Overlay fixed at the foot of the viewport, over the move bar (the teaching-moment choice, #647): the board never moves and the buttons are always visible. */
    inPlaceOfMoveBar: (@Composable () -> Unit)? = null,
    /** Header text replacing the floor plate (the Academy opening game has no floor). */
    plate: String? = null,
    /** AC-JOG-12: false = Jogo livre sem tutor: sem busto, nome nem balão; só o relógio do adversário e os avisos do motor. */
    withTutor: Boolean = true,
    /** True while a dialog covers the bubble: it waits to type its text until the dialog closes. */
    bubblePaused: Boolean = false,
    board: @Composable BoardColumnScope.() -> Unit,
) {
    // AC-PAR-12: the page being read lives above the layout switch (portrait/landscape), which moves the bubble to another place in the tree.
    var bubblePage by rememberSaveable(bubblePages) { mutableStateOf(0) }
    BoxWithConstraints(modifier.fillMaxSize()) {
    val landscape = maxWidth > maxHeight
    // The landscape panel is what the board leaves (62 % of the width at most, a square of the height) minus the paddings; narrow, the bust stacks over the bubble and has no room to spare.
    val widePanel = landscape && maxWidth - 32.dp - minOf(maxHeight, maxWidth * 0.62f) - 16.dp >= NARROW_PANEL
    // The teaching choice (#647, #648) never covers the board: it is a bar under the column, which ends where the bar starts. Portrait, the
    // column scrolls above it; landscape, the board is a little smaller while the choice is open (the square of the height left).
    Column(Modifier.fillMaxSize()) {
    BoardColumn(
        Modifier.padding(horizontal = 16.dp).weight(1f),
        spacing = 10.dp,
        top = { if (plate != null) GameHeader(plate, onBack, onMenu) else MatchHeader(state.floor, state.opponentName, onBack, onMenu) },
    ) {
            // Landscape: the panel scrolls and is taller than the screen, so the move bar at its foot was cut or behind the buttons: it goes first, always in view (#734).
            if (landscape && state.showMoveBar) MoveBar(state.moves, barPly, onNavigate, anchorPly = cursor.shownPly)
            // #632: same for the player's line (turn and his clock): at font 1,3 it sat under the fold, behind the choice bar; with a wide panel it stays in view next to the move bar.
            if (widePanel) PlayerRow(state, gameOver)
            if (withTutor) OpponentRow(state, bubblePages, bubblePage, { bubblePage = it }, onTermClick, onBubbleTap, onNotationTap, speechCue, showAllAtOnce, bubblePaused, underBubble)
            else EngineRow(state, underBubble)
            aboveBoard()
            board()
            if (!widePanel) PlayerRow(state, gameOver)
            if (state.showMoveBar && !landscape) MoveBar(state.moves, barPly, onNavigate, anchorPly = cursor.shownPly)
            Spacer(Modifier.height(8.dp))
    }
    if (inPlaceOfMoveBar != null) {
        Box(
            Modifier.fillMaxWidth().background(ChessTier.colors.background)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) { inPlaceOfMoveBar() }
    }
    }
    }
}

@Composable
private fun MatchHeader(floor: Int, name: String, onBack: () -> Unit, onMenu: () -> Unit) =
    GameHeader(stringResource(Res.string.match_plate, floor, name.uppercase()), onBack, onMenu)

/** Top bar of the game screens: back arrow, centred plate and, when [onMenu] is given, the menu icon. */
@Composable
fun GameHeader(plate: String, onBack: () -> Unit, onMenu: (() -> Unit)? = null) {
    val colors = ChessTier.colors
    val back = stringResource(Res.string.match_back)
    val menu = stringResource(Res.string.match_menu)
    // A Row, not a centred title over the buttons: in a narrow panel (landscape, #570) the title never goes under the back button.
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.defaultMinSize(48.dp, 48.dp)
                .semantics { contentDescription = back }
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { LineIcon(LineIconKind.Back, colors.ink, size = 24.dp) }
        Text(plate, Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 8.dp), style = ChessTier.type.plate, color = colors.ink, textAlign = TextAlign.Center)
        if (onMenu != null) Box(
            Modifier.defaultMinSize(48.dp, 48.dp)
                .semantics { contentDescription = menu }
                .clickable(role = Role.Button, onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) { LineIcon(LineIconKind.Menu, colors.ink, size = 24.dp) } else Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun OpponentRow(state: MatchUiState, bubblePages: List<String>, bubblePage: Int, onBubblePage: (Int) -> Unit, onTermClick: ((String) -> Unit)?, onBubbleTap: () -> Unit, onNotationTap: ((String) -> Unit)?, speechCue: app.chesstier.speech.SpeechCue?, showAllAtOnce: Boolean, bubblePaused: Boolean, underBubble: @Composable () -> Unit) {
    CoachRow(
        name = state.opponentName,
        pose = state.pose,
        expression = state.expression,
        // Her clock sits beside the bust, under the bubble, so it takes no height from the board (#647).
        beside = { if (state.showClocks) GameClock(state.opponentClockSeconds, state.opponentClockRunning) },
        underBubble = underBubble,
    ) {
        TypingSpeechBubble(bubblePages, page = bubblePage, onPageChange = onBubblePage, tailSide = TailSide.Start, onTermClick = onTermClick, onFinishedTap = onBubbleTap, onMove = onNotationTap, cue = speechCue, showAllAtOnce = showAllAtOnce, paused = bubblePaused)
    }
}

/** AC-JOG-12: o adversário do Jogo livre é só o motor: nome, relógio dele e os avisos do motor; nada de tutor. */
@Composable
private fun EngineRow(state: MatchUiState, underBubble: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag("engine-row"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.opponentName, style = ChessTier.type.speech.copy(fontSize = 20.sp), color = ChessTier.colors.ink)
            underBubble()
        }
        if (state.showClocks) GameClock(state.opponentClockSeconds, state.opponentClockRunning)
    }
}

/**
 * The coach line of the game screens: portrait (same art and size everywhere, never stretched), name, and her bubble.
 * Shared by the match and the lição 1 lesson so the portrait and the bubble look the same on every screen.
 */
@Composable
fun CoachRow(
    name: String,
    pose: MatchPose,
    modifier: Modifier = Modifier,
    /** The face the reaction engine asks for (#622); null = the pose decides. */
    expression: Expression? = null,
    /** Slot to the right of the bust, under the bubble (her clock in the match). */
    beside: @Composable () -> Unit = {},
    /** Slot under the bubble, before [beside] (engine notice and silent detail). */
    underBubble: @Composable () -> Unit = {},
    bubble: @Composable () -> Unit,
) {
    val nameStyle = ChessTier.type.speech.copy(fontSize = NAME_SIZE, lineHeight = NAME_SIZE * 1.2f)
    val nameHeight = with(LocalDensity.current) { nameStyle.lineHeight.toDp() }
    // Fixed height: bust + name. A long line or the chip scroll/share this room; the board below never moves (#647).
    // It also holds the bubble window (4 whole lines + its padding) and the row under it (chip/clock), so a long line really shows BUBBLE_LINES lines
    // at any font scale (#734, decisão do Dono em 01/12: 4 linhas também na fonte 1,3). The 4 lines are MEASURED with the same text engine that draws the
    // bubble (not `lineHeight.toDp() × 4`, which can differ from the drawn line on a device with non-linear font scaling), in whole pixels like the
    // bubble's own window. The height depends on the font, never on the text, so the board still never moves with the line.
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val speech = ChessTier.type.speech
    val fourLinesPx = remember(measurer, speech, density) {
        // The larger of the drawn lines and the nominal ones: a line with a notation or a tall glyph can be taller than `lineHeight`.
        maxOf(ceil(measurer.measure("Ágç\nÁgç\nÁgç\nÁgç", speech).getLineBottom(BUBBLE_LINES - 1)), ceil(with(density) { speech.lineHeight.toPx() }) * BUBBLE_LINES)
    }
    val baseHeight = PORTRAIT_HEIGHT + NAME_GAP + nameHeight
    // The row under the bubble is as tall as its tallest item: the 48 dp chip or the clock, which grows with the font.
    val underRowPx = maxOf(ceil(with(density) { UNDER_BUBBLE_ROW.toPx() }), gameClockHeightPx())
    val bubbleHeight = with(density) { (fourLinesPx + ceil((BUBBLE_PADDING + BUBBLE_GAP).toPx()) + underRowPx).toDp() }
    val height = maxOf(baseHeight, bubbleHeight)
    val portrait: @Composable () -> Unit = { Portrait(name, pose, expression) }
    val label: @Composable () -> Unit = { Text(name, style = nameStyle, color = ChessTier.colors.ink) }
    val below: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f, fill = false)) { underBubble() }
            beside()
        }
    }
    // Landscape: the panel scrolls as a whole and the board does not depend on this area, so the bubble shows the whole text (#632, #648).
    val free = app.chesstier.ui.LocalBoardLandscape.current
    BoxWithConstraints(modifier.fillMaxWidth().testTag("sarah-area")) {
        if (maxWidth < NARROW_PANEL) {
            // Narrow panel (landscape): bust and name on top, the bubble under them with the whole width.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    portrait()
                    Column(verticalArrangement = Arrangement.spacedBy(NAME_GAP)) { label(); beside() }
                }
                // In landscape the panel scrolls as a whole (#632): the bubble shows the whole text, never a window of 4 lines cut mid-line.
                if (free) bubble() else CompositionLocalProvider(LocalBubbleLines provides BUBBLE_LINES) { bubble() }
                Box { underBubble() }
            }
        } else {
            Row(Modifier.fillMaxWidth().let { if (free) it.defaultMinSize(minHeight = baseHeight) else it.height(height) }, verticalAlignment = Alignment.Top) {
                Column(Modifier.width(PORTRAIT_WIDTH), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NAME_GAP)) {
                    portrait()
                    label()
                }
                Column(Modifier.weight(1f).let { if (free) it else it.fillMaxHeight() }.padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // The bubble takes what the chip and the clock leave, up to 4 lines, and scrolls inside.
                    // Landscape (free): the panel scrolls, so the height is unbounded and a weight would collapse the bubble to 0 (#649): no weight.
                    // Portrait: no weight. The bubble is measured first with the whole column, so its window is 4 whole lines whatever the row below measures;
                    // a weight made it fight the chip/clock for the leftover height and drop to 3 lines when the reserve was a few px short (#750).
                    Box { if (free) bubble() else CompositionLocalProvider(LocalBubbleLines provides BUBBLE_LINES) { bubble() } }
                    below()
                }
            }
        }
    }
}

/** Pose art when the opponent has it (issue #243); otherwise the tutor placeholder (#583) in the same box, with the pose as caption. */
@Composable
private fun Portrait(name: String, pose: MatchPose, expression: Expression?) {
    val width = PORTRAIT_WIDTH
    val height = PORTRAIT_HEIGHT
    val colors = ChessTier.colors
    val art = matchPortrait(name, pose, expression)
    if (art != null) {
        // Short crossfade between faces (#622); reduced motion swaps the face with no animation.
        Crossfade(art, Modifier.size(width, height).testTag("sarah-bust"), animationSpec = if (LocalReduceMotion.current) snap() else tween(FACE_FADE_MS), label = "face") { face ->
            Image(painterResource(face), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        return
    }
    TutorPlaceholder(name, Modifier.size(width, height), caption = if (pose == MatchPose.Thinking) stringResource(Res.string.match_pose_thinking) else null)
}

@Composable
private fun PlayerRow(state: MatchUiState, gameOver: Boolean) {
    val colors = ChessTier.colors
    val label = when {
        gameOver -> stringResource(Res.string.match_over)
        state.yourTurn -> stringResource(if (state.userColor == PlayerColor.WHITE) Res.string.match_turn_white else Res.string.match_turn_black)
        else -> stringResource(Res.string.match_waiting, state.opponentName.uppercase())
    }
    Row(Modifier.fillMaxWidth().testTag("player-row"), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.match_you), style = ChessTier.type.speech.copy(fontSize = 20.sp), color = colors.ink)
            Text(label, style = ChessTier.type.plate, color = colors.ink, modifier = Modifier.hairline(colors.ink).padding(horizontal = 8.dp, vertical = 4.dp))
        }
        if (state.showClocks) GameClock(state.userClockSeconds, state.userClockRunning)
    }
}
