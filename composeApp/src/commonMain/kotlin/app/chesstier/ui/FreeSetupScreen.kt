package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.engine.EngineKind
import app.chesstier.game.FREE_ELO_DEFAULT
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeLevel
import app.chesstier.game.FREE_COLOR_CHOICES
import app.chesstier.game.FREE_COLOR_DEFAULT
import app.chesstier.game.levelFreeElo
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.TimeControl
import app.chesstier.game.freeEloRange
import app.chesstier.game.parseFreeElo
import app.chesstier.game.stepFreeElo
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.resources.Res
import app.chesstier.ui.kit.DsButton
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
import app.chesstier.resources.free_elo_less
import app.chesstier.resources.free_elo_more
import app.chesstier.resources.free_elo_invalid
import app.chesstier.resources.free_clock_bullet
import app.chesstier.resources.free_clock_blitz
import app.chesstier.resources.free_clock_rapid
import app.chesstier.resources.free_clock_classic
import app.chesstier.resources.free_engine
import app.chesstier.resources.free_engine_maia
import app.chesstier.resources.free_engine_stockfish
import app.chesstier.resources.free_resume
import app.chesstier.resources.free_resume_subtitle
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
    /** The bot starts at the player's own Elo (#367). */
    playerElo: Int = FREE_ELO_DEFAULT,
) {
    var engine by rememberSaveable { mutableStateOf(EngineKind.HUMAN_MAIA) }
    var eloText by rememberSaveable { mutableStateOf(levelFreeElo(EngineKind.HUMAN_MAIA, playerElo, FreeLevel.SAME).toString()) }
    var color by rememberSaveable { mutableStateOf(FREE_COLOR_DEFAULT) }
    var category by rememberSaveable { mutableStateOf<FreeClockCategory?>(null) }
    var rhythmIndex by rememberSaveable { mutableStateOf(0) }
    val board = boardPreference.selected
    val elo = parseFreeElo(engine, eloText)
    val clock = category?.rhythms?.get(rhythmIndex)
    val content: @Composable () -> Unit = {
        FreeSetupContent(
            engine = engine, eloText = eloText, eloValid = elo != null, color = color, category = category, clock = clock, board = board,
            onEngine = { engine = it; eloText = stepFreeElo(it, elo ?: playerElo, 0).toString() },
            onEloText = { eloText = it.filter(Char::isDigit).take(4) },
            onLevel = { eloText = levelFreeElo(engine, playerElo, it).toString() },
            onEloSteps = { eloText = stepFreeElo(engine, elo ?: playerElo, it).toString() },
            onColor = { color = it },
            onCategory = { category = it; rhythmIndex = 0 },
            onRhythm = { rhythmIndex = it },
            onPickBoard = onPickBoard,
            onStart = { elo?.let { onStart(FreeMatchSetup(engine, it, color, board, clock)) } },
        )
    }
    if (onBack != null) FullScreenFrame(onBack, content) else content()
}

@Composable
fun FreeSetupContent(
    engine: EngineKind,
    eloText: String,
    eloValid: Boolean,
    color: FreeMatchColor,
    category: FreeClockCategory?,
    clock: TimeControl?,
    board: CommonBoardSet,
    onEngine: (EngineKind) -> Unit,
    onEloText: (String) -> Unit,
    onLevel: (FreeLevel) -> Unit,
    onEloSteps: (Int) -> Unit,
    onColor: (FreeMatchColor) -> Unit,
    onCategory: (FreeClockCategory?) -> Unit,
    onRhythm: (Int) -> Unit,
    onPickBoard: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = ChessTier.colors
    val engineRange = freeEloRange(engine)
    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(Res.string.free_title), style = ChessTier.type.characterName.copy(color = colors.ink))
            Text(stringResource(Res.string.free_subtitle), style = ChessTier.type.speech.copy(color = colors.support))
            Section(Res.string.free_engine) {
                Choice(stringResource(Res.string.free_engine_maia), engine == EngineKind.HUMAN_MAIA) { onEngine(EngineKind.HUMAN_MAIA) }
                Choice(stringResource(Res.string.free_engine_stockfish), engine == EngineKind.STOCKFISH) { onEngine(EngineKind.STOCKFISH) }
            }
            Section(Res.string.free_elo) {
                FreeLevel.entries.forEach { level -> Choice(levelLabel(level), false) { onLevel(level) } }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                DsButton(stringResource(Res.string.free_elo_less), { onEloSteps(-1) }, Modifier.weight(1f))
                EloField(eloText, eloValid, onEloText, Modifier.weight(1f))
                DsButton(stringResource(Res.string.free_elo_more), { onEloSteps(1) }, Modifier.weight(1f))
            }
            if (!eloValid) Text(stringResource(Res.string.free_elo_invalid, engineRange.first, engineRange.last), style = ChessTier.type.speech.copy(color = colors.accent))
            Section(Res.string.free_color) {
                FREE_COLOR_CHOICES.forEach { option -> Choice(colorLabel(option), color == option) { onColor(option) } }
            }
            Section(Res.string.free_board) {
                Text(board.displayName, style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
                DsButton(stringResource(Res.string.free_board_change), onPickBoard, Modifier.weight(1f))
            }
            Section(Res.string.free_clock) {
                Choice(stringResource(Res.string.free_clock_none), category == null) { onCategory(null) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FreeClockCategory.entries.forEach { option -> Choice(categoryLabel(option), option == category) { onCategory(option) } }
            }
            category?.let { chosen ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chosen.rhythms.forEachIndexed { index, rhythm -> Choice(clockLabel(rhythm), rhythm == clock) { onRhythm(index) } }
                }
            }
        }
        DsButton(stringResource(Res.string.free_start), onStart, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp, end = 3.dp), primary = true, enabled = eloValid)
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
private fun EloField(text: String, valid: Boolean, onChange: (String) -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    BasicTextField(
        value = text,
        onValueChange = onChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = ChessTier.type.action.copy(color = colors.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
        cursorBrush = SolidColor(colors.ink),
        modifier = modifier
            .heightIn(min = 48.dp)
            .border(1.dp, if (valid) colors.support else colors.accent, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    )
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

/** The "Jogo livre" tab while a game is in progress: one tap to go back to it. */
@Composable
fun FreePlayResume(onResume: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp), verticalArrangement = Arrangement.spacedBy(16.dp, androidx.compose.ui.Alignment.CenterVertically)) {
        Text(stringResource(Res.string.free_title), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink))
        Text(stringResource(Res.string.free_resume_subtitle), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
        DsButton(stringResource(Res.string.free_resume), onResume, Modifier.fillMaxWidth().padding(end = 3.dp), primary = true)
    }
}
