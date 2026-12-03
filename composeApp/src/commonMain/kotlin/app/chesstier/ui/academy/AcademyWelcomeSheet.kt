package app.chesstier.ui.academy

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.AcademyWelcomeUi
import app.chesstier.resources.Res
import app.chesstier.resources.academy_welcome_close_cd
import app.chesstier.resources.academy_welcome_confirm
import app.chesstier.resources.academy_welcome_dont_show
import app.chesstier.resources.academy_welcome_elo_body
import app.chesstier.resources.academy_welcome_elo_header
import app.chesstier.resources.academy_welcome_eyebrow
import app.chesstier.resources.academy_welcome_how_body
import app.chesstier.resources.academy_welcome_how_header
import app.chesstier.resources.academy_welcome_openings_body
import app.chesstier.resources.academy_welcome_phase_guided
import app.chesstier.resources.academy_welcome_plans_body
import app.chesstier.resources.academy_welcome_plans_title
import app.chesstier.resources.academy_welcome_phase_hard
import app.chesstier.resources.academy_welcome_phase_pile
import app.chesstier.resources.academy_welcome_phase_solo
import app.chesstier.resources.academy_welcome_title
import app.chesstier.resources.academy_welcome_what_header
import app.chesstier.resources.academy_home_card_endgames_body
import app.chesstier.resources.academy_home_card_endgames_title
import app.chesstier.resources.academy_home_card_middlegame_body
import app.chesstier.resources.academy_home_card_middlegame_title
import app.chesstier.resources.academy_home_card_openings_title
import app.chesstier.resources.academy_home_card_tactics_body
import app.chesstier.resources.academy_home_card_tactics_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.stringResource

/**
 * "Como funciona" bottom sheet (#481). Header and footer stay put and only the middle scrolls, so the buttons are always
 * reachable at 360×640 and with large fonts. Shows nothing when [ui] is not visible; all rules live in `AcademyWelcome`.
 */
private val COMPACT_HEIGHT = 480.dp

@Composable
fun AcademyWelcomeSheet(
    ui: AcademyWelcomeUi,
    onToggle: () -> Unit,
    onConfirm: () -> Unit,
    scroll: ScrollState = rememberScrollState(),
) {
    if (!ui.visible) return
    val colors = ChessTier.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(enabled = true, onClick = onConfirm), contentAlignment = Alignment.BottomCenter) {
        // Short screens (landscape): the fixed parts shrink so the scroll area keeps room for several lines, also at font 1.3 (#809).
        val compact = maxHeight < COMPACT_HEIGHT
        // Leaves a strip of the Academia visible above the sheet, as in the approved board.
        Column(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).heightIn(max = maxHeight * (if (compact) 0.96f else 0.88f))
                .background(colors.bubble).hairline(colors.ink).clickable(enabled = false) {},
        ) {
            Box(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 40.dp, height = 4.dp).background(colors.ink))
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = if (compact) 0.dp else 8.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.academy_welcome_eyebrow), style = ChessTier.type.plate.copy(color = colors.support))
                    val titleSize = if (compact) 24.sp else 32.sp
                    Text(stringResource(Res.string.academy_welcome_title), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = titleSize, lineHeight = titleSize * 1.125f))
                }
                val closeCd = stringResource(Res.string.academy_welcome_close_cd)
                Box(
                    Modifier.size(48.dp).clickable(role = Role.Button, onClick = onConfirm).semantics { contentDescription = closeCd },
                    contentAlignment = Alignment.Center,
                ) { Text("×", style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 30.sp)) }
            }
            Column(
                Modifier.weight(1f, fill = false).scrollCue(scroll, colors.ink, colors.bubble).testTag(WELCOME_SCROLL_TAG)
                    .verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Header(Res.string.academy_welcome_what_header)
                Entry(stringResource(Res.string.academy_home_card_openings_title), stringResource(Res.string.academy_welcome_openings_body))
                Entry(stringResource(Res.string.academy_welcome_plans_title), stringResource(Res.string.academy_welcome_plans_body))
                Entry(stringResource(Res.string.academy_home_card_middlegame_title), stringResource(Res.string.academy_home_card_middlegame_body))
                Entry(stringResource(Res.string.academy_home_card_tactics_title), stringResource(Res.string.academy_home_card_tactics_body))
                Entry(stringResource(Res.string.academy_home_card_endgames_title), stringResource(Res.string.academy_home_card_endgames_body))
                Header(Res.string.academy_welcome_how_header)
                Text(stringResource(Res.string.academy_welcome_how_body), style = ChessTier.type.speech.copy(color = colors.support))
                Phase(1, stringResource(Res.string.academy_welcome_phase_guided))
                Phase(2, stringResource(Res.string.academy_welcome_phase_solo))
                Phase(3, stringResource(Res.string.academy_welcome_phase_hard))
                Phase(4, stringResource(Res.string.academy_welcome_phase_pile))
                Header(Res.string.academy_welcome_elo_header)
                Text(stringResource(Res.string.academy_welcome_elo_body), style = ChessTier.type.speech.copy(color = colors.support))
            }
            val label = stringResource(Res.string.academy_welcome_dont_show)
            val checkbox: @Composable (Modifier) -> Unit = { modifier ->
                Row(
                    modifier.heightIn(min = 48.dp)
                        .clickable(role = Role.Checkbox, onClick = onToggle)
                        .semantics { toggleableState = if (ui.dontShowAgain) ToggleableState.On else ToggleableState.Off },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(24.dp).hairline(colors.ink, 2.dp), contentAlignment = Alignment.Center) {
                        if (ui.dontShowAgain) Box(Modifier.size(14.dp).background(colors.ink))
                    }
                    Text(label, style = ChessTier.type.speech.copy(color = colors.ink, fontSize = 17.sp))
                }
            }
            val confirm: @Composable (Modifier) -> Unit = { modifier ->
                Box(
                    modifier.heightIn(min = 52.dp).background(colors.ink).clickable(role = Role.Button, onClick = onConfirm),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(Res.string.academy_welcome_confirm), style = ChessTier.type.action.copy(color = colors.background, textAlign = TextAlign.Center)) }
            }
            if (compact) {
                // Checkbox and button side by side: one row of fixed height instead of two.
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    checkbox(Modifier.weight(1f))
                    confirm(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    checkbox(Modifier.fillMaxWidth())
                    confirm(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Header(res: org.jetbrains.compose.resources.StringResource) =
    Text(stringResource(res), style = ChessTier.type.plate.copy(color = ChessTier.colors.support), modifier = Modifier.padding(top = 4.dp))

@Composable
private fun Entry(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = ChessTier.type.action.copy(color = ChessTier.colors.ink))
        Text(body, style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
    }
}

@Composable
private fun Phase(number: Int, text: String) {
    val colors = ChessTier.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).background(colors.ink), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = ChessTier.type.action.copy(color = colors.background))
        }
        Text(text, style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
    }
}

/** Test tag of the scrollable middle of the sheet. */
const val WELCOME_SCROLL_TAG = "academy-welcome-scroll"

/**
 * Scroll cue for the sheet's middle: a thin thumb on the right edge (position and size follow [state]) and, while there is
 * more below, a short fade at the bottom edge. Draws nothing when the content fits.
 */
private fun Modifier.scrollCue(state: ScrollState, thumb: Color, fade: Color): Modifier = drawWithContent {
    drawContent()
    val max = state.maxValue
    if (max <= 0) return@drawWithContent
    if (state.value < max) {
        val h = 28.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, fade), startY = size.height - h, endY = size.height), Offset(0f, size.height - h), Size(size.width, h))
    }
    val track = size.height
    val len = (track * track / (track + max)).coerceAtLeast(24.dp.toPx())
    val top = (track - len) * state.value / max
    val w = 4.dp.toPx()
    drawRect(thumb.copy(alpha = 0.55f), Offset(size.width - w - 2.dp.toPx(), top), Size(w, len))
}
