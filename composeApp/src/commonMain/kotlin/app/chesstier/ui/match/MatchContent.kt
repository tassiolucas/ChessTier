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
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.GameClock
import app.chesstier.ui.kit.MoveBar
import app.chesstier.ui.kit.TailSide
import app.chesstier.ui.kit.TypingSpeechBubble
import app.chesstier.ui.kit.dashedBorder
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// HD art is 512×772 (#644): the box keeps that proportion. Never under 96 dp tall on 360×640, never over 120 dp.
private val PORTRAIT_WIDTH = 80.dp
private val PORTRAIT_HEIGHT = 120.dp
// Same proportion, for screens whose board must stay in the first view (#477): the 96 dp floor.
private val PORTRAIT_WIDTH_COMPACT = 64.dp
private const val FACE_FADE_MS = 160
private val PORTRAIT_HEIGHT_COMPACT = 96.dp

/** Below this available height (360×640 with the bottom bar, #494) the portrait shrinks to 96 dp so the whole board fits. */
private val COMPACT_HEIGHT = 600.dp
private const val COMPACT_SCALE = 0.8f // 120 dp × 0.8 = 96 dp
/** Narrowest opponent column, so the clock stays on one line. */
private val CLOCK_COLUMN_MIN = 96.dp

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
    /** Slot right under the coach bubble (the "Ver aula" chip, #579). */
    underBubble: @Composable () -> Unit = {},
    aboveBoard: @Composable () -> Unit = {},
    /** Header text replacing the floor plate (the Academy opening game has no floor). */
    plate: String? = null,
    board: @Composable BoardColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
    val scale = if (maxHeight < COMPACT_HEIGHT) COMPACT_SCALE else 1f
    // Portrait: header pinned over the scrolling column. Landscape (#570): the board is the square of the height, the rest beside it.
    BoardColumn(
        Modifier.padding(horizontal = 16.dp),
        spacing = 10.dp,
        top = { if (plate != null) GameHeader(plate, onBack, onMenu) else MatchHeader(state.floor, state.opponentName, onBack, onMenu) },
    ) {
            OpponentRow(state, bubblePages, onTermClick, onBubbleTap, onNotationTap, scale, speechCue, showAllAtOnce)
            underBubble()
            aboveBoard()
            board()
            PlayerRow(state, gameOver)
            if (state.showMoveBar) MoveBar(state.moves, cursor.shownPly, onNavigate)
            Spacer(Modifier.height(8.dp))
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
private fun OpponentRow(state: MatchUiState, bubblePages: List<String>, onTermClick: ((String) -> Unit)?, onBubbleTap: () -> Unit, onNotationTap: ((String) -> Unit)?, scale: Float, speechCue: app.chesstier.speech.SpeechCue?, showAllAtOnce: Boolean) {
    CoachRow(
        name = state.opponentName,
        pose = state.pose,
        expression = state.expression,
        scale = scale,
        minColumnWidth = CLOCK_COLUMN_MIN,
        below = { if (state.showClocks) GameClock(state.opponentClockSeconds, state.opponentClockRunning) },
    ) {
        TypingSpeechBubble(bubblePages, tailSide = TailSide.Start, onTermClick = onTermClick, onFinishedTap = onBubbleTap, onMove = onNotationTap, cue = speechCue, showAllAtOnce = showAllAtOnce)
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
    below: @Composable ColumnScope.() -> Unit = {},
    /** Same art in the same proportion, smaller: for screens whose board must stay in the first view (#477). */
    compact: Boolean = false,
    /** Shrinks the portrait on short screens so the whole board fits (#494). */
    scale: Float = 1f,
    /** Keeps the column wide enough for a clock on one line. */
    minColumnWidth: Dp = 0.dp,
    bubble: @Composable () -> Unit,
) {
    val width = maxOf((if (compact) PORTRAIT_WIDTH_COMPACT else PORTRAIT_WIDTH) * scale, minColumnWidth)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
            Portrait(name, pose, expression, compact, scale)
            Text(name, style = ChessTier.type.speech.copy(fontSize = if (compact) 14.sp else if (scale < 1f) 16.sp else 20.sp), color = ChessTier.colors.ink)
            below()
        }
        Box(Modifier.weight(1f).padding(start = 6.dp)) { bubble() }
    }
}

/** Pose art when the opponent has it (issue #243); otherwise a dashed placeholder carries the name and the pose (#127). */
@Composable
private fun Portrait(name: String, pose: MatchPose, expression: Expression?, compact: Boolean = false, scale: Float = 1f) {
    val width = (if (compact) PORTRAIT_WIDTH_COMPACT else PORTRAIT_WIDTH) * scale
    val height = (if (compact) PORTRAIT_HEIGHT_COMPACT else PORTRAIT_HEIGHT) * scale
    val colors = ChessTier.colors
    val art = matchPortrait(name, pose, expression)
    if (art != null) {
        // Short crossfade between faces (#622); reduced motion swaps the face with no animation.
        Crossfade(art, Modifier.size(width, height), animationSpec = if (LocalReduceMotion.current) snap() else tween(FACE_FADE_MS), label = "face") { face ->
            Image(painterResource(face), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        return
    }
    Column(
        Modifier.size(width, height).dashedBorder(colors.ink),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(name, style = ChessTier.type.action.copy(fontSize = 14.sp), color = colors.ink)
        if (pose == MatchPose.Thinking) {
            Text(stringResource(Res.string.match_pose_thinking), style = ChessTier.type.speech.copy(fontSize = 14.sp), color = colors.support)
        }
    }
}

@Composable
private fun PlayerRow(state: MatchUiState, gameOver: Boolean) {
    val colors = ChessTier.colors
    val label = when {
        gameOver -> stringResource(Res.string.match_over)
        state.yourTurn -> stringResource(if (state.userColor == PlayerColor.WHITE) Res.string.match_turn_white else Res.string.match_turn_black)
        else -> stringResource(Res.string.match_waiting, state.opponentName.uppercase())
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.match_you), style = ChessTier.type.speech.copy(fontSize = 20.sp), color = colors.ink)
            Text(label, style = ChessTier.type.plate, color = colors.ink, modifier = Modifier.hairline(colors.ink).padding(horizontal = 8.dp, vertical = 4.dp))
        }
        if (state.showClocks) GameClock(state.userClockSeconds, state.userClockRunning)
    }
}
