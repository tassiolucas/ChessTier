package app.chesstier.ui.academy

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.AcademyCard
import app.chesstier.academy.AcademyHomeState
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
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.academy_home_eyebrow), style = ChessTier.type.plate.copy(color = ChessTier.colors.support))
            Text(stringResource(Res.string.academy_home_title), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink, fontSize = 38.sp, lineHeight = 42.sp))
            Text(stringResource(Res.string.academy_home_subtitle), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
        }
        state.resume?.let { ContinueCard(it, onContinue) }
        state.cards.forEach { AreaCard(it) { onOpenArea(it.id) } }
    }
}

@Composable
private fun ContinueCard(resume: AcademyResume, onContinue: (AcademyResume) -> Unit) {
    val colors = ChessTier.colors
    Row(
        Modifier.fillMaxWidth().flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.ink).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.academy_home_continue), style = ChessTier.type.plate.copy(color = colors.support))
            Text(resume.title, style = ChessTier.type.action.copy(color = colors.ink))
            Text(resume.detail, style = ChessTier.type.speech.copy(color = colors.support))
        }
        Box(
            Modifier.background(colors.ink).clickable(role = Role.Button) { onContinue(resume) }.padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(Res.string.academy_home_continue_button), style = ChessTier.type.action.copy(color = colors.background)) }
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.academy_home_recommended, tutorBandLabel(card.recommended)), style = ChessTier.type.plate.copy(color = colors.ink))
            val status = if (card.available) stringResource(texts.unit, card.progress.done, card.progress.total)
            else stringResource(Res.string.academy_home_coming_soon)
            Text(status, style = ChessTier.type.plate.copy(color = colors.support))
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    val colors = ChessTier.colors
    Box(Modifier.fillMaxWidth().height(10.dp).hairline(colors.ink, 1.dp)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(colors.ink))
    }
}
