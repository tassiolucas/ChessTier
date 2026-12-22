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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeLevel
import app.chesstier.game.FREE_COLOR_CHOICES
import app.chesstier.game.FREE_COLOR_DEFAULT
import app.chesstier.game.FreeOpponent
import app.chesstier.game.freeOpponentElo
import app.chesstier.game.freeOpponentKind
import app.chesstier.game.levelFreeElo
import app.chesstier.journey.Roster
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
import app.chesstier.resources.free_elo_value
import app.chesstier.resources.free_clock_bullet
import app.chesstier.resources.free_clock_blitz
import app.chesstier.resources.free_clock_rapid
import app.chesstier.resources.free_clock_classic
import app.chesstier.resources.free_engine
import app.chesstier.resources.free_engine_maia
import app.chesstier.resources.free_engine_stockfish
import app.chesstier.resources.free_start
import app.chesstier.resources.free_continue
import app.chesstier.resources.free_new_game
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
    /** Tutors already presented in the Lições (AC-JOG-13): the only ones the opponent sheet offers. */
    presentedTutors: List<String> = emptyList(),
    /** AC-JOG-17: with a saved or running game, "Continuar partida" goes back to it; the start button then reads "Nova partida". */
    onContinue: (() -> Unit)? = null,
) {
    var engine by rememberSaveable { mutableStateOf(EngineKind.HUMAN_MAIA) }
    var elo by rememberSaveable { mutableStateOf(levelFreeElo(EngineKind.HUMAN_MAIA, playerElo, FreeLevel.SAME)) }
    var color by rememberSaveable { mutableStateOf(FREE_COLOR_DEFAULT) }
    var category by rememberSaveable { mutableStateOf<FreeClockCategory?>(null) }
    var rhythmIndex by rememberSaveable { mutableStateOf(0) }
    // Until the slider is touched the base Elo follows the profile (AC-JOG-05): switching the engine must not leave Maia's 1100 floor behind.
    var eloTouched by rememberSaveable { mutableStateOf(false) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var tutorId by rememberSaveable { mutableStateOf<String?>(null) }
    var level by rememberSaveable { mutableStateOf(FreeLevel.SAME) }
    // Back closes the sheet first, also on the tab (no onBack there): otherwise it would leave the app.
    PlatformBackHandler(enabled = sheetOpen, onBack = { sheetOpen = false })
    val board = boardPreference.selected
    val clock = category?.rhythms?.get(rhythmIndex)
    val content: @Composable () -> Unit = {
      androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        FreeSetupContent(
            engine = engine, elo = elo, color = color, category = category, clock = clock, board = board,
            onEngine = { engine = it; elo = if (eloTouched) elo.coerceIn(freeEloRange(it)) else levelFreeElo(it, playerElo, FreeLevel.SAME) },
            onElo = { eloTouched = true; elo = snapFreeElo(engine, it) },
            onColor = { color = it },
            onCategory = { category = it; rhythmIndex = 0 },
            onRhythm = { rhythmIndex = it },
            onPickBoard = onPickBoard,
            onStart = { sheetOpen = true },
            onContinue = onContinue,
        )
        if (sheetOpen) {
            val tutors = presentedTutors.mapNotNull(Roster::byId)
            // A tutor that stopped being offered (state restored) falls back to the engine.
            val chosen = tutorId?.takeIf { id -> tutors.any { it.id == id } }?.let { FreeOpponent.Tutor(it) } ?: FreeOpponent.Engine
            FreeOpponentSheet(
                tutors = tutors, selected = chosen, level = level,
                eloOf = { o -> freeOpponentElo(o, freeOpponentKind(o, engine, elo, level), elo, level) },
                onSelect = { tutorId = (it as? FreeOpponent.Tutor)?.id },
                onLevel = { level = it },
                onPlay = {
                    sheetOpen = false
                    onStart(
                        when (chosen) {
                            FreeOpponent.Engine -> freeOpponentKind(chosen, engine, elo, level).let { kind -> FreeMatchSetup(kind, freeOpponentElo(chosen, kind, elo, level), color, board, clock) }
                            is FreeOpponent.Tutor -> FreeMatchSetup(EngineKind.STOCKFISH, freeOpponentElo(chosen, EngineKind.STOCKFISH, elo, level), color, board, clock, tutorId = chosen.id)
                        },
                    )
                },
                onDismiss = { sheetOpen = false },
            )
        }
      }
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
    onElo: (Float) -> Unit,
    onColor: (FreeMatchColor) -> Unit,
    onCategory: (FreeClockCategory?) -> Unit,
    onRhythm: (Int) -> Unit,
    onPickBoard: () -> Unit,
    onStart: () -> Unit,
    onContinue: (() -> Unit)? = null,
) {
    val colors = ChessTier.colors
    val engineRange = freeEloRange(engine)
    val start: @Composable (Modifier) -> Unit = { m ->
        Column(m.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp, end = 3.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            onContinue?.let { DsButton(stringResource(Res.string.free_continue), it, Modifier.fillMaxWidth().testTag("free-continue")) }
            DsButton(stringResource(if (onContinue != null) Res.string.free_new_game else Res.string.free_start), onStart, Modifier.fillMaxWidth().testTag("free-start"), primary = true)
        }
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
