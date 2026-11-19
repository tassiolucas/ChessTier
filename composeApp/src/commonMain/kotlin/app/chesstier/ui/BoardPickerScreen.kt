package app.chesstier.ui

import androidx.compose.foundation.Canvas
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
import app.chesstier.resources.board_picker_use
import app.chesstier.resources.welcome_start
import app.chesstier.resources.welcome_subtitle
import app.chesstier.resources.welcome_title
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

/** Sample of the four pieces shown on each card: white king, black queen, white knight, black pawn. */
private val SAMPLE = listOf('K', 'q', 'N', 'p')

/**
 * Entry point for the Options menu (#235): board picker bound to the persisted [preference].
 * [onDone] runs after "Usar <nome>" saved the choice, [onBack] leaves without saving.
 */
@Composable
fun BoardPickerRoute(preference: BoardPreference, onBack: () -> Unit, onDone: () -> Unit = onBack) {
    FullScreenFrame(onBack) {
        BoardPickerScreen(
            selected = preference.selected,
            onUse = {
                preference.select(it)
                onDone()
            },
        )
    }
}

/** First-run welcome (#346): the 5e picker under a welcome header; "Começar" saves the board and calls [onDone]. */
@Composable
fun WelcomeRoute(preference: BoardPreference, onDone: () -> Unit) {
    val start = stringResource(Res.string.welcome_start)
    BoardPickerScreen(
        selected = preference.selected,
        onUse = {
            preference.select(it)
            onDone()
        },
        title = stringResource(Res.string.welcome_title),
        subtitle = stringResource(Res.string.welcome_subtitle),
        useLabel = { start },
    )
}

/** Board picker (design 2k): 11 common sets, one selected, "Usar <nome>" confirms. */
@Composable
fun BoardPickerScreen(
    selected: CommonBoardSet,
    onUse: (CommonBoardSet) -> Unit,
    title: String = stringResource(Res.string.board_picker_title),
    subtitle: String = stringResource(Res.string.board_picker_subtitle),
    useLabel: @Composable (CommonBoardSet) -> String = { stringResource(Res.string.board_picker_use, it.displayName) },
) {
    var current by remember(selected) { mutableStateOf(selected) }
    val colors = ChessTier.colors
    // The grid scrolls; the confirm button is a fixed footer, so it is on screen at any height or font scale (#475).
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 17.dp)) {
            Text(title, style = ChessTier.type.characterName.copy(color = colors.ink))
            Text(
                subtitle,
                style = ChessTier.type.speech.copy(color = colors.support),
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            CommonBoardSet.entries.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { set ->
                        SetCard(set, set == current, Modifier.weight(1f)) { current = set }
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
        ChessButton(
            label = useLabel(current),
            kind = ButtonKind.Primary,
            onClick = { onUse(current) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 8.dp),
        )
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
