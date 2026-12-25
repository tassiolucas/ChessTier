package app.chesstier.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.game.FreeLevel
import app.chesstier.game.FreeOpponent
import app.chesstier.journey.Opponent
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.free_level_easier
import app.chesstier.resources.free_level_harder
import app.chesstier.resources.free_level_same
import app.chesstier.resources.free_opp_elo
import app.chesstier.resources.free_opp_engine
import app.chesstier.resources.free_opp_engine_hint
import app.chesstier.resources.free_opp_level
import app.chesstier.resources.free_opp_play
import app.chesstier.resources.free_opp_title
import app.chesstier.resources.free_opp_tutors_hint
import app.chesstier.ui.kit.DsBottomSheet
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.MIN_TOUCH_TARGET
import app.chesstier.ui.match.lessonBust
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Bottom sheet shown by "Começar a partida" (AC-JOG-13, #790 fase 2): who the player faces (the engine without a tutor, or a tutor already presented
 * in the Lições, with that tutor's fixed Elo) and the difficulty. [tutors] holds only presented tutors (an absent tutor is not drawn, not even locked).
 * [eloOf] is the effective Elo each row would play at for the selected [level] (engine: the player's base; tutor: the fixed Elo of the tutor, both ±100).
 */
@Composable
fun FreeOpponentSheet(
    tutors: List<Opponent>,
    selected: FreeOpponent,
    level: FreeLevel,
    eloOf: (FreeOpponent) -> Int,
    onSelect: (FreeOpponent) -> Unit,
    onLevel: (FreeLevel) -> Unit,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ChessTier.colors
    DsBottomSheet(onDismiss) { landscape ->
        val opponents: @Composable () -> Unit = {
            OpponentRow(
                name = stringResource(Res.string.free_opp_engine), detail = stringResource(Res.string.free_opp_engine_hint),
                elo = eloOf(FreeOpponent.Engine), bust = null, initial = null, selected = selected == FreeOpponent.Engine,
            ) { onSelect(FreeOpponent.Engine) }
            if (tutors.isNotEmpty()) {
                Text(stringResource(Res.string.free_opp_tutors_hint), style = ChessTier.type.plate.copy(color = colors.support))
                tutors.forEach { tutor ->
                    OpponentRow(
                        name = tutor.name, detail = null, elo = eloOf(FreeOpponent.Tutor(tutor.id)), bust = lessonBust(tutor.name), bustAlignment = bustThumbnailAlignment(tutor.id), initial = tutor.name.first(),
                        selected = selected == FreeOpponent.Tutor(tutor.id),
                    ) { onSelect(FreeOpponent.Tutor(tutor.id)) }
                }
            }
        }
        val difficulty: @Composable () -> Unit = {
            Text(stringResource(Res.string.free_opp_level), style = ChessTier.type.plate.copy(color = colors.support))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FreeLevel.entries.forEach { option ->
                    DsButton(levelText(option), { onLevel(option) }, Modifier.weight(1f), primary = option == level, horizontalPadding = 4.dp)
                }
            }
            DsButton(stringResource(Res.string.free_opp_play), onPlay, Modifier.fillMaxWidth().padding(top = 4.dp, end = 3.dp), primary = true)
        }
        Text(stringResource(Res.string.free_opp_title), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = if (landscape) 24.sp else 30.sp))
        Spacer(Modifier.height(12.dp))
        if (landscape) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { opponents() }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { difficulty() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { opponents(); Spacer(Modifier.height(4.dp)); difficulty() }
        }
    }
}

@Composable
private fun OpponentRow(name: String, detail: String?, elo: Int, bust: org.jetbrains.compose.resources.DrawableResource?, initial: Char?, bustAlignment: androidx.compose.ui.Alignment = Alignment.TopCenter, selected: Boolean, onClick: () -> Unit) {
    val colors = ChessTier.colors
    val look = if (selected) Modifier.flatShadow(colors.ink, 3.dp).background(colors.ink) else Modifier.background(colors.bubble).hairline(colors.ink)
    val text = if (selected) colors.background else colors.ink
    Row(
        Modifier.fillMaxWidth().padding(end = if (selected) 3.dp else 0.dp).then(look).clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(MIN_TOUCH_TARGET).clipToBounds().background(colors.support.copy(alpha = 0.18f)), Alignment.Center) {
            when {
                bust != null -> Image(painterResource(bust), null, Modifier.size(MIN_TOUCH_TARGET), contentScale = ContentScale.Crop, alignment = bustAlignment)
                initial != null -> TutorPlaceholder(name, Modifier.fillMaxSize())
                else -> Text("♞", style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 24.sp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = ChessTier.type.action.copy(color = text))
            detail?.let { Text(it, style = ChessTier.type.plate.copy(color = text)) }
        }
        Text(stringResource(Res.string.free_opp_elo, elo), style = ChessTier.type.action.copy(color = text))
    }
}

@Composable
private fun levelText(level: FreeLevel): String = stringResource(
    when (level) {
        FreeLevel.EASIER -> Res.string.free_level_easier
        FreeLevel.SAME -> Res.string.free_level_same
        FreeLevel.HARDER -> Res.string.free_level_harder
    },
)
