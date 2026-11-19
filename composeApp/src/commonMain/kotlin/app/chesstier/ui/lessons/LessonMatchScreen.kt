package app.chesstier.ui.lessons

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.chesstier.game.PlayerColor
import app.chesstier.resources.*
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PaperButton
import app.chesstier.ui.SpeechBubble
import app.chesstier.ui.match.lessonBust
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What the resident match screen (2j) shows; the decisions come from the facade. */
data class LessonMatchUi(
    val name: String,
    val elo: Int,
    val kicker: String,
    val speech: String,
    val turn: String,
    val placement: String,
    val theirClock: String,
    val yourClock: String,
    /** "AULA 5 DE 15" line under the board; empty hides it. */
    val footer: String = "",
)

/** Resident match (2j); with [optionsOpen] the Options sheet of 2j-b covers the bottom. */
@Composable
fun LessonMatchScreen(
    ui: LessonMatchUi,
    optionsOpen: Boolean,
    onOptions: () -> Unit,
    onCloseOptions: () -> Unit,
    onBoard: () -> Unit,
    onAppearance: () -> Unit,
    onHint: () -> Unit,
    onResign: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(ui.kicker, style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.accent))
            ResidentHeader(ui)
            SpeechBubble(ui.speech, Modifier.fillMaxWidth())
            ChessBoardView(
                placement = ui.placement, userColor = PlayerColor.WHITE, orientation = null, highlight = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(ui.turn, style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(Res.string.lesson_match_no_moves), style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support))
                }
                Text("${stringResource(Res.string.lesson_match_you)}  ${ui.yourClock}", style = MaterialTheme.typography.titleMedium)
            }
            if (ui.footer.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(ui.footer, style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.support))
                    Text(stringResource(Res.string.lesson_provisional), style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.support))
                }
            }
            PaperButton(stringResource(Res.string.lesson_match_options), onOptions, Modifier.fillMaxWidth())
        }
        if (optionsOpen) OptionsSheet(onCloseOptions, onBoard, onAppearance, onHint, onResign)
    }
}

@Composable
private fun ResidentHeader(ui: LessonMatchUi) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val bust = lessonBust(ui.name)
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(ChessTier.colors.bubble)
                .border(1.dp, ChessTier.colors.line, RoundedCornerShape(10.dp)),
        ) {
            if (bust != null) Image(painterResource(bust), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        }
        Column(Modifier.weight(1f)) {
            Text(ui.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "${stringResource(Res.string.lesson_match_resident)} · ${stringResource(Res.string.lesson_match_elo, ui.elo)}",
                style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support),
            )
        }
        Text(ui.theirClock, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun OptionsSheet(onClose: () -> Unit, onBoard: () -> Unit, onAppearance: () -> Unit, onHint: () -> Unit, onResign: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(onClick = onClose)) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(ChessTier.colors.bubble, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.lesson_match_options_title), style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.accent))
            OptionRow("${stringResource(Res.string.lesson_match_board)} ›", onBoard)
            OptionRow(stringResource(Res.string.lesson_match_appearance), onAppearance)
            OptionRow(stringResource(Res.string.lesson_match_hint), onHint)
            OptionRow(stringResource(Res.string.lesson_match_resign), onResign)
            PaperButton(stringResource(Res.string.lesson_match_close), onClose, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun OptionRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
    )
}
