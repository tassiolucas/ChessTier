package app.chesstier.ui.match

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.game.PlayerColor
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchPose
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

private val PORTRAIT_WIDTH = 104.dp
private val PORTRAIT_HEIGHT = 124.dp

/** Below this available height (360×640 with the bottom bar, #494) the portrait shrinks so the whole board fits. */
private val COMPACT_HEIGHT = 600.dp
private const val COMPACT_SCALE = 0.72f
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
    aboveBoard: @Composable ColumnScope.() -> Unit = {},
    board: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
    val scale = if (maxHeight < COMPACT_HEIGHT) COMPACT_SCALE else 1f
    Column(Modifier.fillMaxSize()) {
        MatchHeader(state.floor, state.opponentName, onBack, onMenu)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OpponentRow(state, bubblePages, onTermClick, onBubbleTap, onNotationTap, scale)
            aboveBoard()
            board()
            PlayerRow(state, gameOver)
            if (state.showMoveBar) MoveBar(state.moves, cursor.shownPly, onNavigate)
            Spacer(Modifier.height(8.dp))
        }
    }
    }
}

@Composable
private fun MatchHeader(floor: Int, name: String, onBack: () -> Unit, onMenu: () -> Unit) {
    val colors = ChessTier.colors
    val back = stringResource(Res.string.match_back)
    val menu = stringResource(Res.string.match_menu)
    Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.align(Alignment.CenterStart).defaultMinSize(48.dp, 48.dp)
                .semantics { contentDescription = back }
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { LineIcon(LineIconKind.Back, colors.ink, size = 24.dp) }
        Text(
            stringResource(Res.string.match_plate, floor, name.uppercase()),
            style = ChessTier.type.plate,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier.align(Alignment.CenterEnd).defaultMinSize(48.dp, 48.dp)
                .semantics { contentDescription = menu }
                .clickable(role = Role.Button, onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) { LineIcon(LineIconKind.Menu, colors.ink, size = 24.dp) }
    }
}

@Composable
private fun OpponentRow(state: MatchUiState, bubblePages: List<String>, onTermClick: ((String) -> Unit)?, onBubbleTap: () -> Unit, onNotationTap: ((String) -> Unit)?, scale: Float) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(maxOf(PORTRAIT_WIDTH * scale, CLOCK_COLUMN_MIN)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Portrait(state.opponentName, state.pose, scale)
            Text(state.opponentName, style = ChessTier.type.speech.copy(fontSize = if (scale < 1f) 16.sp else 20.sp), color = ChessTier.colors.ink)
            if (state.showClocks) GameClock(state.opponentClockSeconds, state.opponentClockRunning)
        }
        Box(Modifier.weight(1f).padding(start = 6.dp)) {
            TypingSpeechBubble(bubblePages, tailSide = TailSide.Start, onTermClick = onTermClick, onFinishedTap = onBubbleTap, onMove = onNotationTap)
        }
    }
}

/** Pose art when the opponent has it (issue #243); otherwise a dashed placeholder carries the name and the pose (#127). */
@Composable
private fun Portrait(name: String, pose: MatchPose, scale: Float) {
    val colors = ChessTier.colors
    val art = matchPortrait(name, pose)
    if (art != null) {
        Image(
            painterResource(art),
            contentDescription = null,
            modifier = Modifier.size(PORTRAIT_WIDTH * scale, PORTRAIT_HEIGHT * scale),
            contentScale = ContentScale.Fit,
        )
        return
    }
    Column(
        Modifier.size(PORTRAIT_WIDTH * scale, PORTRAIT_HEIGHT * scale).dashedBorder(colors.ink),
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
