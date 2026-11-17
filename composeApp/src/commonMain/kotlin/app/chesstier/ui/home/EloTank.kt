package app.chesstier.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.journey.EloChange
import app.chesstier.journey.EloMeter
import app.chesstier.resources.Res
import app.chesstier.resources.elo_celebration_ceiling
import app.chesstier.resources.elo_celebration_continue
import app.chesstier.resources.elo_celebration_title
import app.chesstier.resources.elo_tank_label
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PaperButton
import app.chesstier.ui.PaperCard
import org.jetbrains.compose.resources.stringResource

/** "Tank" of the Elo (#367): fills from the band floor to the current tutor's ceiling. */
@Composable
fun EloTank(meter: EloMeter, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val fill by animateFloatAsState(meter.fraction, label = "eloTank")
    val label = stringResource(Res.string.elo_tank_label, meter.elo, meter.ceiling)
    Column(modifier.semantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(colors.bubble).border(1.dp, colors.ink, RoundedCornerShape(6.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(colors.accent))
        }
        Text(label, style = ChessTier.type.plate.copy(color = colors.support))
    }
}

/** Shown once after an Elo rise; says so when the tank is full and only the tutor's challenge is left. */
@Composable
fun EloCelebration(change: EloChange, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    PaperCard(modifier.fillMaxWidth().padding(16.dp)) {
        Text(stringResource(Res.string.elo_celebration_title, change.delta, change.after), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink))
        if (change.reachedCeiling) Text(stringResource(Res.string.elo_celebration_ceiling), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
        PaperButton(stringResource(Res.string.elo_celebration_continue), onContinue, Modifier.fillMaxWidth(), primary = true)
    }
}
