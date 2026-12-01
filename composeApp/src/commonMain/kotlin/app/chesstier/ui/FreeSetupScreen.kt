package app.chesstier.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.unit.sp
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeLevel
import app.chesstier.game.FREE_COLOR_CHOICES
import app.chesstier.game.FREE_COLOR_DEFAULT
import app.chesstier.game.levelFreeElo
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.TimeControl
import app.chesstier.game.freeEloRange
import app.chesstier.game.snapFreeElo
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.resources.Res
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.DsSlider
import app.chesstier.resources.free_board
import app.chesstier.resources.free_board_change
import app.chesstier.resources.free_clock
import app.chesstier.resources.free_clock_increment
import app.chesstier.resources.free_clock_minutes
import app.chesstier.resources.free_clock_none
import app.chesstier.resources.free_color
import app.chesstier.resources.free_color_black
import app.chesstier.resources.free_color_white
import app.chesstier.resources.free_elo
import app.chesstier.resources.free_level_easier
import app.chesstier.resources.free_level_harder
import app.chesstier.resources.free_level_same
import app.chesstier.resources.free_elo_value
import app.chesstier.resources.free_clock_bullet
import app.chesstier.resources.free_clock_blitz
import app.chesstier.resources.free_clock_rapid
import app.chesstier.resources.free_clock_classic
import app.chesstier.resources.free_engine
import app.chesstier.resources.free_engine_maia
import app.chesstier.resources.free_engine_stockfish
import app.chesstier.resources.free_start
import app.chesstier.resources.free_subtitle
import app.chesstier.resources.free_title
import org.jetbrains.compose.resources.stringResource

/** Free match preparation (a full screen with [onBack], or the body of the "Jogo livre" tab without it): keeps the draft while the board picker is open, builds the [FreeMatchSetup] on start. */
@Composable
fun FreeSetupRoute(
    boardPreference: BoardPreference,
    onBack: (() -> Unit)?,
    onPickBoard: () -> Unit,
    onStart: (FreeMatchSetup) -> Unit,
    /** The profile's current Elo: the bot starts there and the three levels are relative to it (#367, #545). Required, so no entry point can forget it. */
    playerElo: Int,
) {
    var engine by rememberSaveable { mutableStateOf(EngineKind.HUMAN_MAIA) }
    var elo by rememberSaveable { mutableStateOf(levelFreeElo(EngineKind.HUMAN_MAIA, playerElo, FreeLevel.SAME)) }
    var color by rememberSaveable { mutableStateOf(FREE_COLOR_DEFAULT) }
    var category by rememberSaveable { mutableStateOf<FreeClockCategory?>(null) }
    var rhythmIndex by rememberSaveable { mutableStateOf(0) }
    val board = boardPreference.selected
    val clock = category?.rhythms?.get(rhythmIndex)
    val content: @Composable () -> Unit = {
        FreeSetupContent(
            engine = engine, elo = elo, color = color, category = category, clock = clock, board = board,
            onEngine = { engine = it; elo = elo.coerceIn(freeEloRange(it)) },
            onLevel = { elo = levelFreeElo(engine, playerElo, it) },
            onElo = { elo = snapFreeElo(engine, it) },
            onColor = { color = it },
            onCategory = { category = it; rhythmIndex = 0 },
            onRhythm = { rhythmIndex = it },
            onPickBoard = onPickBoard,
            onStart = { onStart(FreeMatchSetup(engine, elo, color, board, clock)) },
        )
    }
    if (onBack != null) FullScreenFrame(onBack, content) else content()
}

@Composable
fun FreeSetupContent(
    engine: EngineKind,
    elo: Int,
    color: FreeMatchColor,
    category: FreeClockCategory?,
    clock: TimeControl?,
    board: CommonBoardSet,
    onEngine: (EngineKind) -> Unit,
    onLevel: (FreeLevel) -> Unit,
    onElo: (Float) -> Unit,
    onColor: (FreeMatchColor) -> Unit,
    onCategory: (FreeClockCategory?) -> Unit,
    onRhythm: (Int) -> Unit,
    onPickBoard: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = ChessTier.colors
    val engineRange = freeEloRange(engine)
    val start: @Composable (Modifier) -> Unit = { m ->
        DsButton(stringResource(Res.string.free_start), onStart, m.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp, end = 3.dp), primary = true)
    }
    val heading: @Composable (compact: Boolean) -> Unit = { compact ->
        // Landscape (#749): the tab body is only ~275 dp tall once the status bar and the bottom bar are discounted, so the title is smaller and fits one line.
        val title = if (compact) ChessTier.type.characterName.copy(fontSize = 30.sp, lineHeight = 34.sp) else ChessTier.type.characterName
        val subtitle = if (compact) ChessTier.type.speech.copy(fontSize = 14.sp, lineHeight = 18.sp) else ChessTier.type.speech
        Text(stringResource(Res.string.free_title), style = title.copy(color = colors.ink))
        Text(stringResource(Res.string.free_subtitle), style = subtitle.copy(color = colors.support))
    }
    val opponent: @Composable () -> Unit = {
        Section(Res.string.free_engine) {
            Choice(stringResource(Res.string.free_engine_maia), engine == EngineKind.HUMAN_MAIA) { onEngine(EngineKind.HUMAN_MAIA) }
            Choice(stringResource(Res.string.free_engine_stockfish), engine == EngineKind.STOCKFISH) { onEngine(EngineKind.STOCKFISH) }
        }
        // Two per row, like the clock: three in a row broke "pouco" in the middle at 640x360 with font 1.3 (AC-LAY-01).
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.free_elo), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
            FreeLevel.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    row.forEach { level -> Choice(levelLabel(level), false) { onLevel(level) } }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        DsSlider(
            value = elo.toFloat(),
            range = engineRange.first.toFloat()..engineRange.last.toFloat(),
            onValueChange = onElo,
            valueText = stringResource(Res.string.free_elo_value, elo),
            description = stringResource(Res.string.free_elo),
            minText = engineRange.first.toString(),
            maxText = engineRange.last.toString(),
        )
    }
    val game: @Composable (perRow: Int, compact: Boolean) -> Unit = { perRow, compact ->
        Section(Res.string.free_color) {
            FREE_COLOR_CHOICES.forEach { option -> Choice(colorLabel(option), color == option) { onColor(option) } }
        }
        if (compact) {
            // Label above the name, beside the button: one row (~47 dp) instead of label + row (~70 dp).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.free_board), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
                    Text(board.displayName, style = ChessTier.type.action.copy(color = colors.ink))
                }
                DsButton(stringResource(Res.string.free_board_change), onPickBoard, Modifier.weight(1f))
            }
        } else {
            Section(Res.string.free_board) {
                Text(board.displayName, style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
                DsButton(stringResource(Res.string.free_board_change), onPickBoard, Modifier.weight(1f))
            }
        }
        Section(Res.string.free_clock) {
            Choice(stringResource(Res.string.free_clock_none), category == null) { onCategory(null) }
        }
        // Two buttons per row (2x2) in both orientations, so a label such as "Clássico" never breaks in the middle of a word, at any font size (#570, gate v1 AC-JOG-03).
        FreeClockCategory.entries.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option -> Choice(categoryLabel(option), option == category) { onCategory(option) } }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        category?.let { chosen ->
            chosen.rhythms.withIndex().toList().chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (index, rhythm) -> Choice(clockLabel(rhythm), rhythm == clock) { onRhythm(index) } }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 17.dp)) {
        if (maxWidth > maxHeight) {
            // Landscape (#570): the opponent on the left, the game on the right with "Começar" at the end of it; nothing hides the Elo.
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    heading(true); opponent()
                }
                // #749: "Começar" scrolls with the game column (not pinned), so on 640x360 the clock buttons get the whole height instead of a sliver above a fixed bar.
                // 8 dp between sections (not 12): above the bottom bar at font 1,3 the tab body is only ~299 dp, and Bullet/Blitz must end inside it before any scroll.
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    game(2, true)
                    start(Modifier)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) { heading(false); opponent(); game(2, false) }
                start(Modifier)
            }
        }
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
    DsButton(label, onClick, Modifier.weight(1f), primary = selected)
}

@Composable
private fun levelLabel(level: FreeLevel): String = stringResource(
    when (level) {
        FreeLevel.EASIER -> Res.string.free_level_easier
        FreeLevel.SAME -> Res.string.free_level_same
        FreeLevel.HARDER -> Res.string.free_level_harder
    },
)

@Composable
private fun colorLabel(color: FreeMatchColor): String = stringResource(
    when (color) {
        FreeMatchColor.WHITE -> Res.string.free_color_white
        FreeMatchColor.BLACK -> Res.string.free_color_black
        FreeMatchColor.RANDOM -> error("the setup does not offer a draw")
    },
)

@Composable
private fun categoryLabel(category: FreeClockCategory): String = stringResource(
    when (category) {
        FreeClockCategory.BULLET -> Res.string.free_clock_bullet
        FreeClockCategory.BLITZ -> Res.string.free_clock_blitz
        FreeClockCategory.RAPID -> Res.string.free_clock_rapid
        FreeClockCategory.CLASSIC -> Res.string.free_clock_classic
    },
)

@Composable
private fun clockLabel(clock: TimeControl?): String = when {
    clock == null -> stringResource(Res.string.free_clock_none)
    clock.incrementMs == 0L -> stringResource(Res.string.free_clock_minutes, (clock.initialMs / 60_000).toInt())
    else -> stringResource(Res.string.free_clock_increment, (clock.initialMs / 60_000).toInt(), (clock.incrementMs / 1000).toInt())
}
