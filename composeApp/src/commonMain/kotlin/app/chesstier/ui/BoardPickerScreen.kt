package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.resources.Res
import app.chesstier.resources.board_picker_selected
import app.chesstier.resources.board_picker_subtitle
import app.chesstier.resources.board_picker_title
import app.chesstier.resources.board_picker_applied
import app.chesstier.resources.welcome_start
import app.chesstier.resources.welcome_subtitle
import app.chesstier.resources.welcome_title
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Sample of the four pieces shown on each card: white king, black queen, white knight, black pawn. */
/** How long the 'Tabuleiro: X' notice stays visible before the picker closes. */
private const val APPLIED_NOTICE_MS = 1200L

private val SAMPLE = listOf('K', 'q', 'N', 'p')

/**
 * Entry point for the Options menu (#235): a tap on a board applies and persists it at once (#508),
 * with a short notice; there is no confirm button. [onBack] leaves the screen.
 */
@Composable
fun BoardPickerRoute(preference: BoardPreference, onBack: () -> Unit) {
    FullScreenFrame(onBack) {
        BoardPickerScreen(selected = preference.selected, onPick = { preference.select(it) }, onApplied = onBack)
    }
}

/** First-run welcome (#346): the same picker under a welcome header; a tap marks, "Começar" saves and calls [onDone]. */
@Composable
fun WelcomeRoute(preference: BoardPreference, onDone: () -> Unit) {
    BoardPickerScreen(
        selected = preference.selected,
        onPick = {},
        title = stringResource(Res.string.welcome_title),
        subtitle = stringResource(Res.string.welcome_subtitle),
        confirm = BoardPickerConfirm(stringResource(Res.string.welcome_start)) {
            preference.select(it)
            onDone()
        },
    )
}

/** Confirm button for flows that must continue after the choice (welcome); null means tap-to-apply. */
class BoardPickerConfirm(val label: String, val onConfirm: (CommonBoardSet) -> Unit)

/**
 * Board picker (design 2k): 11 common sets, one selected. Without [confirm] a tap calls [onPick] and shows
 * a short notice; with it a tap only marks the card and the button confirms.
 */
@Composable
fun BoardPickerScreen(
    selected: CommonBoardSet,
    onPick: (CommonBoardSet) -> Unit,
    title: String = stringResource(Res.string.board_picker_title),
    subtitle: String = stringResource(Res.string.board_picker_subtitle),
    confirm: BoardPickerConfirm? = null,
    onApplied: (() -> Unit)? = null,
) {
    var current by remember(selected) { mutableStateOf(selected) }
    var notice by remember { mutableStateOf<String?>(null) }
    var taps by remember { mutableStateOf(0) }
    // After applying, leave the notice up briefly and then close the picker (#508).
    LaunchedEffect(taps) {
        if (taps > 0 && onApplied != null) {
            delay(APPLIED_NOTICE_MS)
            onApplied()
        }
    }
    val applied = stringResource(Res.string.board_picker_applied, current.displayName)
    val colors = ChessTier.colors
    Box(Modifier.fillMaxSize()) {
    // The grid scrolls; the confirm button is a fixed footer, so it is on screen at any height or font scale (#475).
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 17.dp, end = 17.dp, top = 12.dp)) { // top: the title never touches the screen edge in landscape (#570)
            Text(title, style = ChessTier.type.characterName.copy(color = colors.ink))
            Text(
                subtitle,
                style = ChessTier.type.speech.copy(color = colors.support),
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            CommonBoardSet.entries.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { set ->
                        SetCard(set, set == current, Modifier.weight(1f)) {
                            current = set
                            if (confirm == null) {
                                onPick(set)
                                notice = set.displayName
                                taps++
                            }
                        }
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
        if (confirm != null) {
            ChessButton(
                label = confirm.label,
                kind = ButtonKind.Primary,
                onClick = { confirm.onConfirm(current) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 8.dp),
            )
        }
    }
        if (notice != null) {
            Text(
                applied,
                style = ChessTier.type.action.copy(color = colors.background),
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp).background(colors.ink).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SetCard(set: CommonBoardSet, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = ChessTier.colors
    val description = if (selected) stringResource(Res.string.board_picker_selected, set.displayName) else set.displayName
    Column(
        modifier
            .border(if (selected) 3.dp else 1.dp, if (selected) colors.ink else colors.line)
            .semantics { contentDescription = description }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SamplePieces(set, Modifier.fillMaxWidth().aspectRatio(2f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(set.displayName, style = ChessTier.type.action.copy(color = colors.ink))
            if (selected) Text("✓", style = ChessTier.type.action.copy(color = colors.ink))
        }
    }
}

/** Four sample pieces of [set] on alternating squares, in the set's own art and day colors. */
@Composable
private fun SamplePieces(set: CommonBoardSet, modifier: Modifier) {
    val style = rememberBoardStyle(CommonBoards.of(set), night = false)
    Canvas(modifier) {
        val cell = Size(size.width / SAMPLE.size, size.height)
        SAMPLE.forEachIndexed { i, piece ->
            val rect = Rect(Offset(cell.width * i, 0f), cell)
            drawRect(if (i % 2 == 0) style.board.light else style.board.dark, rect.topLeft, cell)
            style.pieces.draw(this, piece, rect)
        }
    }
}
