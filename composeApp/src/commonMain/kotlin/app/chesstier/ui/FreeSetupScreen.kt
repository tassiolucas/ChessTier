package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.engine.EngineKind
import app.chesstier.game.FREE_CLOCKS
import app.chesstier.game.FREE_ELO_DEFAULT
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.TimeControl
import app.chesstier.game.stepFreeElo
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.resources.Res
import app.chesstier.resources.free_board
import app.chesstier.resources.free_board_change
import app.chesstier.resources.free_clock
import app.chesstier.resources.free_clock_increment
import app.chesstier.resources.free_clock_minutes
import app.chesstier.resources.free_clock_none
import app.chesstier.resources.free_color
import app.chesstier.resources.free_color_black
import app.chesstier.resources.free_color_random
import app.chesstier.resources.free_color_white
import app.chesstier.resources.free_elo
import app.chesstier.resources.free_elo_less
import app.chesstier.resources.free_elo_more
import app.chesstier.resources.free_elo_value
import app.chesstier.resources.free_engine
import app.chesstier.resources.free_engine_maia
import app.chesstier.resources.free_engine_stockfish
import app.chesstier.resources.free_start
import app.chesstier.resources.free_subtitle
import app.chesstier.resources.free_title
import org.jetbrains.compose.resources.stringResource

/** Free match preparation: keeps the draft while the board picker is open, builds the [FreeMatchSetup] on start. */
@Composable
fun FreeSetupRoute(
    boardPreference: BoardPreference,
    onBack: () -> Unit,
    onPickBoard: () -> Unit,
    onStart: (FreeMatchSetup) -> Unit,
) {
    var engine by rememberSaveable { mutableStateOf(EngineKind.HUMAN_MAIA) }
    var elo by rememberSaveable { mutableStateOf(FREE_ELO_DEFAULT) }
    var color by rememberSaveable { mutableStateOf(FreeMatchColor.RANDOM) }
    var clockIndex by rememberSaveable { mutableStateOf(0) }
    val board = boardPreference.selected
    FullScreenFrame(onBack) {
        FreeSetupContent(
            engine = engine, elo = elo, color = color, clock = FREE_CLOCKS[clockIndex], board = board,
            onEngine = { engine = it; elo = stepFreeElo(it, elo, 0) },
            onEloSteps = { elo = stepFreeElo(engine, elo, it) },
            onColor = { color = it },
            onClock = { clockIndex = FREE_CLOCKS.indexOf(it) },
            onPickBoard = onPickBoard,
            onStart = { onStart(FreeMatchSetup(engine, elo, color, board, FREE_CLOCKS[clockIndex])) },
        )
    }
}

@Composable
fun FreeSetupContent(
    engine: EngineKind,
    elo: Int,
    color: FreeMatchColor,
    clock: TimeControl?,
    board: CommonBoardSet,
    onEngine: (EngineKind) -> Unit,
    onEloSteps: (Int) -> Unit,
    onColor: (FreeMatchColor) -> Unit,
    onClock: (TimeControl?) -> Unit,
    onPickBoard: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = ChessTier.colors
    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(Res.string.free_title), style = ChessTier.type.characterName.copy(color = colors.ink))
            Text(stringResource(Res.string.free_subtitle), style = ChessTier.type.speech.copy(color = colors.support))
            Section(Res.string.free_engine) {
                Choice(stringResource(Res.string.free_engine_maia), engine == EngineKind.HUMAN_MAIA) { onEngine(EngineKind.HUMAN_MAIA) }
                Choice(stringResource(Res.string.free_engine_stockfish), engine == EngineKind.STOCKFISH) { onEngine(EngineKind.STOCKFISH) }
            }
            Section(Res.string.free_elo) {
                PaperButton(stringResource(Res.string.free_elo_less), { onEloSteps(-1) }, Modifier.weight(1f))
                Text(stringResource(Res.string.free_elo_value, elo), style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
                PaperButton(stringResource(Res.string.free_elo_more), { onEloSteps(1) }, Modifier.weight(1f))
            }
            Section(Res.string.free_color) {
                Choice(stringResource(Res.string.free_color_white), color == FreeMatchColor.WHITE) { onColor(FreeMatchColor.WHITE) }
                Choice(stringResource(Res.string.free_color_black), color == FreeMatchColor.BLACK) { onColor(FreeMatchColor.BLACK) }
                Choice(stringResource(Res.string.free_color_random), color == FreeMatchColor.RANDOM) { onColor(FreeMatchColor.RANDOM) }
            }
            Section(Res.string.free_board) {
                Text(board.displayName, style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
                PaperButton(stringResource(Res.string.free_board_change), onPickBoard, Modifier.weight(1f))
            }
            Section(Res.string.free_clock) {
                FREE_CLOCKS.forEach { option -> Choice(clockLabel(option), option == clock) { onClock(option) } }
            }
        }
        PaperButton(stringResource(Res.string.free_start), onStart, Modifier.fillMaxWidth().padding(vertical = 12.dp), primary = true)
    }
}

@Composable
private fun Section(title: org.jetbrains.compose.resources.StringResource, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    PaperButton(label, onClick, Modifier.weight(1f), primary = selected)
}

@Composable
private fun clockLabel(clock: TimeControl?): String = when {
    clock == null -> stringResource(Res.string.free_clock_none)
    clock.incrementMs == 0L -> stringResource(Res.string.free_clock_minutes, (clock.initialMs / 60_000).toInt())
    else -> stringResource(Res.string.free_clock_increment, (clock.initialMs / 60_000).toInt(), (clock.incrementMs / 1000).toInt())
}
