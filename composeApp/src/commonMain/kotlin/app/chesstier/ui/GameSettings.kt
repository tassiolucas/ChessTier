package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.chesstier.TrainingFacade
import app.chesstier.assets.HeavyDownloadMode
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.TeachMode
import app.chesstier.game.AnimationSpeed
import app.chesstier.game.OpponentPace
import app.chesstier.resources.Res
import app.chesstier.resources.help_menu_row
import app.chesstier.resources.match_menu_board
import app.chesstier.resources.match_menu_pace
import app.chesstier.resources.match_menu_pace_fast
import app.chesstier.resources.match_menu_pace_normal
import app.chesstier.resources.match_menu_pace_slow
import app.chesstier.resources.match_menu_teach_title
import app.chesstier.resources.match_menu_voice_off
import app.chesstier.resources.match_menu_voice_on
import app.chesstier.resources.match_menu_text_all_at_once_off
import app.chesstier.resources.match_menu_text_all_at_once_on
import app.chesstier.resources.match_menu_voice_unavailable
import app.chesstier.resources.match_menu_close
import app.chesstier.resources.settings_animation_speed
import app.chesstier.resources.settings_heavy_held
import app.chesstier.resources.settings_heavy_hint
import app.chesstier.resources.settings_heavy_mobile
import app.chesstier.resources.settings_heavy_title
import app.chesstier.resources.settings_heavy_wifi
import app.chesstier.resources.settings_game_title
import app.chesstier.resources.settings_coach_comments_title
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Duration of a piece slide on the board; provided by the app from the saved [AnimationSpeed]. */
val LocalSlideMs = staticCompositionLocalOf { AnimationSpeed.NORMAL.slideMs }

/** Side padding of buttons inside the sheets: narrow so a label fits on one line on a 360 dp screen (#396). */
internal val SHEET_BUTTON_PADDING = 8.dp

/** Most options per row of a [ChoiceRow]; more than this go to a second row so labels keep one line. */
private const val MAX_OPTIONS_PER_ROW = 3

/** Primary = dark fill with a flat shadow; secondary = white with a border (design system). */
@Composable
fun SettingButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    ChessButton(
        label,
        if (selected) ButtonKind.Primary else ButtonKind.Secondary,
        onClick,
        modifier.let { if (selected) it.flatShadow(colors.support, 3.dp) else it.background(colors.bubble) },
        SHEET_BUTTON_PADDING,
    )
}

/** A titled row of mutually exclusive choices. */
@Composable
fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        // Equal-width cells; a 4-option row becomes 2x2 (rows of ceil(n/2)) instead of squeezing four labels.
        val perRow = if (options.size > MAX_OPTIONS_PER_ROW) (options.size + 1) / 2 else options.size
        for (rowOptions in options.chunked(perRow)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in rowOptions) SettingButton(label(option), option == selected, { onSelect(option) }, Modifier.weight(1f))
            }
        }
    }
}

internal fun OpponentPace.label(): StringResource = when (this) {
    OpponentPace.FAST -> Res.string.match_menu_pace_fast
    OpponentPace.NORMAL -> Res.string.match_menu_pace_normal
    OpponentPace.SLOW -> Res.string.match_menu_pace_slow
}

internal fun AnimationSpeed.label(): StringResource = when (this) {
    AnimationSpeed.FAST -> Res.string.match_menu_pace_fast
    AnimationSpeed.NORMAL -> Res.string.match_menu_pace_normal
    AnimationSpeed.SLOW -> Res.string.match_menu_pace_slow
}

/** Board choice, opponent pace and piece animation speed: the same block in the Início menu and in "Seu jogo". */
@Composable
fun GameAdjustments(facade: TrainingFacade, onBoardPicker: () -> Unit) {
    var pace by remember { mutableStateOf(facade.opponentPace.selected) }
    var speed by remember { mutableStateOf(facade.animationSpeed.selected) }
    ChessButton(stringResource(Res.string.match_menu_board), ButtonKind.Secondary, onBoardPicker, Modifier.fillMaxWidth())
    ChoiceRow(stringResource(Res.string.match_menu_pace), OpponentPace.entries, pace, { stringResource(it.label()) }) {
        facade.opponentPace.select(it); pace = it
    }
    ChoiceRow(stringResource(Res.string.settings_animation_speed), AnimationSpeed.entries, speed, { stringResource(it.label()) }) {
        facade.animationSpeed.select(it); speed = it
    }
}

/** Voice toggle plus the coach's teach mode and comment frequency. */
@Composable
fun VoiceAndCoachSettings(facade: TrainingFacade, scope: CoroutineScope) {
    val profile by facade.profile.collectAsState()
    ChoiceRow(
        stringResource(Res.string.match_menu_teach_title), TeachMode.entries,
        TeachMode.byId(profile.teachMode), { stringResource(teachModeLabel(it)) },
    ) { mode -> scope.launch { facade.setTeachMode(mode) } }
    ChoiceRow(
        stringResource(Res.string.settings_coach_comments_title), CoachFrequency.entries,
        CoachFrequency.byId(profile.coachFrequency), { stringResource(coachFrequencyLabel(it)) },
    ) { scope.launch { facade.setCoachFrequency(it) } }
    SettingButton(
        stringResource(
            when {
                !facade.voiceAvailable -> Res.string.match_menu_voice_unavailable
                profile.voiceMuted -> Res.string.match_menu_voice_off
                else -> Res.string.match_menu_voice_on
            },
        ),
        selected = !profile.voiceMuted && facade.voiceAvailable,
        onClick = { scope.launch { facade.setMuted(!profile.voiceMuted) } },
        modifier = Modifier.fillMaxWidth(),
    )
    // Accessibility (#612): the bubble shows the whole line at once instead of revealing the words with the voice.
    SettingButton(
        stringResource(if (profile.showFullTextAtOnce) Res.string.match_menu_text_all_at_once_on else Res.string.match_menu_text_all_at_once_off),
        selected = profile.showFullTextAtOnce,
        onClick = { scope.launch { facade.setShowFullTextAtOnce(!profile.showFullTextAtOnce) } },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "Baixar conteúdo pesado" (AC-REL-11): Wi-Fi only (default) or Wi-Fi and mobile data, for every heavy download. */
@Composable
fun HeavyDownloadSetting(facade: TrainingFacade) {
    var mode by remember { mutableStateOf(facade.downloadSettings.mode) }
    val held by facade.voiceHeldForWifi.collectAsState()
    // Full-width stacked choices: "Wi-Fi e dados móveis" does not fit half a row at 360 dp (SheetButtonsOneLineTest).
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.settings_heavy_title), style = MaterialTheme.typography.titleMedium)
        for (option in HeavyDownloadMode.entries) {
            SettingButton(
                stringResource(if (option == HeavyDownloadMode.WifiOnly) Res.string.settings_heavy_wifi else Res.string.settings_heavy_mobile),
                option == mode, { facade.downloadSettings.mode = option; mode = option }, Modifier.fillMaxWidth(),
            )
        }
    }
    Text(
        stringResource(if (held && mode == HeavyDownloadMode.WifiOnly) Res.string.settings_heavy_held else Res.string.settings_heavy_hint),
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag("heavy-download-hint"),
    )
}

/** Card dialog of the design system: border and flat shadow, no rounded orange blocks. */
@Composable
fun CardDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) { CardPanel(title, content) }
}

/** The card itself, without the dialog window. */
@Composable
internal fun CardPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = ChessTier.colors
    run {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 680.dp)
                .flatShadow(colors.ink).background(colors.bubble).hairline(colors.ink)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            content()
        }
    }
}

/** "Ajustes do jogo": menu of the Início "⋯" button. */
@Composable
fun HomeSettingsMenu(facade: TrainingFacade, onBoardPicker: () -> Unit, onDismiss: () -> Unit, onProgress: (() -> Unit)? = null, onHelp: () -> Unit = {}) {
    CardDialog(stringResource(Res.string.settings_game_title), onDismiss) {
        if (onProgress != null) ChessButton(app.chesstier.ui.progress.ProgressTexts.TITLE, ButtonKind.Secondary, { onDismiss(); onProgress() }, Modifier.fillMaxWidth())
        HomeSettingsContent(facade, onBoardPicker, onDismiss, onHelp)
    }
}

/** Body of "Ajustes do jogo", without the dialog window. */
@Composable
internal fun ColumnScope.HomeSettingsContent(facade: TrainingFacade, onBoardPicker: () -> Unit, onDismiss: () -> Unit, onHelp: () -> Unit = {}) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    run {
        GameAdjustments(facade) { onDismiss(); onBoardPicker() }
        VoiceAndCoachSettings(facade, scope)
        HeavyDownloadSetting(facade)
        ChessButton(stringResource(Res.string.help_menu_row), ButtonKind.Secondary, { onDismiss(); onHelp() }, Modifier.fillMaxWidth()) // AC-LAY-15
        ChessButton(stringResource(Res.string.match_menu_close), ButtonKind.Secondary, onDismiss, Modifier.fillMaxWidth())
    }
}
