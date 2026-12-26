package app.chesstier.ui.academy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import app.chesstier.academy.AcademyWelcomeUi
import app.chesstier.resources.academy_home_help_cd
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyCard
import app.chesstier.academy.AcademyHomeState
import app.chesstier.academy.openings.OpeningSuggestion
import app.chesstier.academy.openings.SuggestionReason
import app.chesstier.academy.AcademyResume
import app.chesstier.resources.Res
import app.chesstier.resources.academy_home_card_endgames_body
import app.chesstier.resources.academy_home_card_endgames_title
import app.chesstier.resources.academy_home_card_endgames_unit
import app.chesstier.resources.academy_home_card_middlegame_body
import app.chesstier.resources.academy_home_card_middlegame_title
import app.chesstier.resources.academy_home_card_middlegame_unit
import app.chesstier.resources.academy_home_card_openings_body
import app.chesstier.resources.academy_home_card_openings_title
import app.chesstier.resources.academy_home_card_openings_unit
import app.chesstier.resources.academy_home_card_tactics_body
import app.chesstier.resources.academy_home_card_tactics_title
import app.chesstier.resources.academy_home_card_tactics_unit
import app.chesstier.resources.academy_home_coming_soon
import app.chesstier.resources.academy_home_continue
import app.chesstier.resources.academy_home_continue_button
import app.chesstier.resources.academy_home_eyebrow
import app.chesstier.academy.tutorBandLabel
import app.chesstier.resources.academy_history_button
import app.chesstier.resources.academy_history_left
import app.chesstier.resources.academy_history_loss_many
import app.chesstier.resources.academy_history_loss_one
import app.chesstier.resources.academy_history_overline
import app.chesstier.resources.academy_history_played
import app.chesstier.resources.academy_home_recommended
import app.chesstier.resources.academy_home_subtitle
import app.chesstier.resources.academy_home_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Academia main screen (6b): where you stopped, and the four studies with progress and recommended level. */
@Composable
fun AcademyHomeScreen(
    state: AcademyHomeState,
    onOpenArea: (AcademyAreaId) -> Unit,
    onContinue: (AcademyResume) -> Unit,
    welcome: AcademyWelcomeUi = AcademyWelcomeUi(),
    onHelp: () -> Unit = {},
    onWelcomeToggle: () -> Unit = {},
    onWelcomeConfirm: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    /** The line the player's own games point to (#467); null with too little history, and the screen is as it always was. */
    suggestion: OpeningSuggestion? = null,
    onTrainSuggestion: (OpeningSuggestion) -> Unit = {},
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize()
                // The sheet's scrim covers the screen: what is behind it is not reachable (touch, TalkBack, layout checks).
                .then(if (welcome.visible) Modifier.clearAndSetSemantics {} else Modifier)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(Res.string.academy_home_eyebrow), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
                    Text(stringResource(Res.string.academy_home_title), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 38.sp, lineHeight = 42.sp))
                }
                HelpButton(onHelp)
            }
            Text(stringResource(Res.string.academy_home_subtitle), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
            state.resume?.let { ContinueCard(it, onContinue) }
            suggestion?.let { SuggestionCard(it, onTrainSuggestion) }
            state.cards.forEach { AreaCard(it) { onOpenArea(it.id) } }
        }
        AcademyWelcomeSheet(welcome, onWelcomeToggle, onWelcomeConfirm, onOpenHelp = onOpenHelp)
    }
}

/** "?" that reopens the welcome sheet; 48dp touch target around a 30dp ring. */
@Composable
private fun HelpButton(onClick: () -> Unit) {
    val ink = ChessTier.colors.ink
    val cd = stringResource(Res.string.academy_home_help_cd)
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(32.dp).border(2.dp, ink, CircleShape), contentAlignment = Alignment.Center) {
            Text("?", style = ChessTier.type.action.copy(color = ink, fontSize = 18.sp))
        }
    }
}

@Composable
private fun ContinueCard(resume: AcademyResume, onContinue: (AcademyResume) -> Unit) =
    ActionCard(
        stringResource(Res.string.academy_home_continue), resume.title, listOf(resume.detail),
        stringResource(Res.string.academy_home_continue_button),
    ) { onContinue(resume) }

/** The suggested line and why: every sentence is a count of the player's own games ([OpeningSuggestion] holds nothing else). */
@Composable
private fun SuggestionCard(suggestion: OpeningSuggestion, onTrain: (OpeningSuggestion) -> Unit) {
    val details = buildList {
        add(stringResource(Res.string.academy_history_played, suggestion.playedInOpening, suggestion.window))
        when (val reason = suggestion.reason) {
            is SuggestionReason.LeftBook -> add(stringResource(Res.string.academy_history_left, reason.move))
            is SuggestionReason.Losses ->
                add(if (reason.count == 1) stringResource(Res.string.academy_history_loss_one) else stringResource(Res.string.academy_history_loss_many, reason.count))
            null -> {}
        }
    }
    ActionCard(
        stringResource(Res.string.academy_history_overline),
        suggestion.lineName?.let { "${suggestion.title}: $it" } ?: suggestion.title, details,
        stringResource(Res.string.academy_history_button),
    ) { onTrain(suggestion) }
}

/** Card with a label, a title, lines of detail and one button: "continue where you stopped" and the history's suggestion share it. */
@Composable
private fun ActionCard(label: String, title: String, details: List<String>, button: String, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Row(
        Modifier.fillMaxWidth().flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.ink).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = ChessTier.type.plate.copy(color = colors.support))
            Text(title, style = ChessTier.type.action.copy(color = colors.ink))
            details.forEach { Text(it, style = ChessTier.type.speech.copy(color = colors.support)) }
        }
        Box(
            Modifier.background(colors.ink).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Text(button, style = ChessTier.type.action.copy(color = colors.background)) }
    }
}

private class AreaTexts(val title: StringResource, val body: StringResource, val unit: StringResource, val icon: LineIconKind)

private fun textsOf(id: AcademyAreaId) = when (id) {
    AcademyAreaId.OPENINGS -> AreaTexts(Res.string.academy_home_card_openings_title, Res.string.academy_home_card_openings_body, Res.string.academy_home_card_openings_unit, LineIconKind.Chalkboard)
    AcademyAreaId.MIDDLEGAME -> AreaTexts(Res.string.academy_home_card_middlegame_title, Res.string.academy_home_card_middlegame_body, Res.string.academy_home_card_middlegame_unit, LineIconKind.Board)
    AcademyAreaId.TACTICS -> AreaTexts(Res.string.academy_home_card_tactics_title, Res.string.academy_home_card_tactics_body, Res.string.academy_home_card_tactics_unit, LineIconKind.Hint)
    AcademyAreaId.ENDGAMES -> AreaTexts(Res.string.academy_home_card_endgames_title, Res.string.academy_home_card_endgames_body, Res.string.academy_home_card_endgames_unit, LineIconKind.Diamond)
}

@Composable
private fun AreaCard(card: AcademyCard, onClick: () -> Unit) {
    val colors = ChessTier.colors
    val texts = textsOf(card.id)
    Column(
        Modifier.fillMaxWidth().flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.ink)
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LineIcon(texts.icon, colors.ink, size = 28.dp)
            Text(stringResource(texts.title), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 28.sp, lineHeight = 32.sp), modifier = Modifier.weight(1f))
            LineIcon(LineIconKind.Next, colors.ink, size = 20.dp)
        }
        Text(stringResource(texts.body), style = ChessTier.type.speech.copy(color = colors.support))
        ProgressBar(card.progress.fraction)
        val status = if (card.available) stringResource(texts.unit, card.progress.done, card.progress.total)
        else stringResource(Res.string.academy_home_coming_soon)
        AreaFooter(stringResource(Res.string.academy_home_recommended, tutorBandLabel(card.recommended)), status)
    }
}

/**
 * Recommended band (left, takes the free width and wraps) and counter (right, never squeezed to zero).
 * [onBounds] reports both texts' bounds (recommended, status) so a test can prove they do not overlap.
 */
@Composable
internal fun AreaFooter(recommended: String, status: String, onBounds: (Rect, Rect) -> Unit = { _, _ -> }) {
    val colors = ChessTier.colors
    var first by remember { mutableStateOf(Rect.Zero) }
    var second by remember { mutableStateOf(Rect.Zero) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(recommended, style = ChessTier.type.plate.copy(color = colors.ink), modifier = Modifier.weight(1f).onGloballyPositioned { first = it.boundsInRoot(); onBounds(first, second) })
        Text(status, style = ChessTier.type.plate.copy(color = colors.support, textAlign = TextAlign.End), modifier = Modifier.onGloballyPositioned { second = it.boundsInRoot(); onBounds(first, second) })
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    val colors = ChessTier.colors
    Box(Modifier.fillMaxWidth().height(10.dp).hairline(colors.ink, 1.dp)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(colors.ink))
    }
}
