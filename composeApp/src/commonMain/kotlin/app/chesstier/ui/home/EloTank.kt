package app.chesstier.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.HardCard
import app.chesstier.academy.training.Overline
import app.chesstier.celebration.CelebrationKind
import app.chesstier.resources.academy_training_elo_gained
import app.chesstier.resources.elo_celebration_gain
import app.chesstier.resources.elo_celebration_now
import app.chesstier.ui.kit.LocalButtonTextAudit
import app.chesstier.ui.rememberCelebration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import app.chesstier.ui.good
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
import app.chesstier.resources.elo_tank_label
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.DsButton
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

/**
 * Shown once after an Elo rise (#560): a centred dialog over a scrim. The gain is the headline, the new Elo is the quiet line
 * under it, then the primary "Continuar". Same entrance as the end screens (#487): pop, confetti, the Elo counting, the jingle.
 * Says so when the tank is full and only the tutor's challenge is left.
 */
@Composable
fun EloCelebration(change: EloChange, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val frame = rememberCelebration(CelebrationKind.TRAINING, cardCount = 1)
    val audit = LocalButtonTextAudit.current ?: {}
    val shown = frame.eloShown(change.before, change.after)
    Box(
        modifier.fillMaxSize().background(colors.ink.copy(alpha = SCRIM_ALPHA)).testTag("elo-scrim")
            .clickable(interactionSource = null, indication = null, enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        DiamondConfetti(Modifier.align(Alignment.TopCenter), frame.confetti, CelebrationKind.TRAINING.intensity)
        HardCard(
            Modifier.padding(horizontal = 24.dp, vertical = 16.dp).widthIn(max = 360.dp).fillMaxWidth()
                .heightIn(max = 560.dp).testTag("elo-dialog").semantics { paneTitle = "Elo" },
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Overline(stringResource(Res.string.academy_training_elo_gained), align = TextAlign.Center)
                Text(
                    stringResource(Res.string.elo_celebration_gain, shown - change.before),
                    modifier = Modifier.graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale }.testTag("elo-gain"),
                    style = ChessTier.type.characterName.copy(color = colors.good, fontSize = 52.sp, lineHeight = 56.sp),
                    textAlign = TextAlign.Center, maxLines = 1, onTextLayout = audit,
                )
                Text(
                    stringResource(Res.string.elo_celebration_now, shown),
                    modifier = Modifier.testTag("elo-now"),
                    style = ChessTier.type.action.copy(color = colors.ink, fontSize = 16.sp),
                    textAlign = TextAlign.Center, onTextLayout = audit,
                )
                if (change.reachedCeiling) {
                    Text(
                        stringResource(Res.string.elo_celebration_ceiling),
                        modifier = Modifier.graphicsLayer { alpha = frame.cards[0] }.padding(top = 4.dp).testTag("elo-ceiling"),
                        style = ChessTier.type.speech.copy(color = colors.support), textAlign = TextAlign.Center, onTextLayout = audit,
                    )
                }
                Box(Modifier.padding(top = 10.dp)) {
                    DsButton(stringResource(Res.string.elo_celebration_continue), onContinue, Modifier.fillMaxWidth().testTag("elo-continue"), primary = true)
                }
            }
        }
    }
}

private const val SCRIM_ALPHA = 0.55f
