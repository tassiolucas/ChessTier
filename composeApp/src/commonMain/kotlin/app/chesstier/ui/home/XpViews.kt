package app.chesstier.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.HardCard
import app.chesstier.academy.training.Overline
import app.chesstier.celebration.CelebrationKind
import app.chesstier.resources.Res
import app.chesstier.resources.elo_celebration_continue
import app.chesstier.resources.level_up_overline
import app.chesstier.resources.level_up_subtitle
import app.chesstier.resources.level_up_title
import app.chesstier.resources.xp_bar_label
import app.chesstier.resources.xp_gain
import app.chesstier.resources.xp_level
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.good
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.LocalButtonTextAudit
import app.chesstier.ui.rememberCelebration
import app.chesstier.xp.LevelProgress
import app.chesstier.xp.LevelUp
import app.chesstier.xp.XpGain
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

const val XP_LEVEL_TAG = "xp-level"
const val XP_BAR_TAG = "xp-bar"
const val XP_GAIN_TAG = "xp-gain"
const val LEVEL_UP_TAG = "level-up"
const val LEVEL_UP_CONTINUE_TAG = "level-up-continue"

/** Nível da conta e barra de XP (AC-TRE-25), ao lado do tanque do Elo na Início. */
@Composable
fun XpBar(level: LevelProgress, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val fill by animateFloatAsState(level.fraction, label = "xpBar")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.testTag(XP_BAR_TAG).fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(colors.bubble).border(1.dp, colors.ink, RoundedCornerShape(6.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(colors.good))
        }
        Text(stringResource(Res.string.xp_level, level.level), Modifier.testTag(XP_LEVEL_TAG), style = ChessTier.type.plate.copy(color = colors.ink))
        Text(stringResource(Res.string.xp_bar_label, level.xpInLevel, level.xpForNext), style = ChessTier.type.plate.copy(color = colors.support))
    }
}

private const val GAIN_COUNT_MS = 900
private const val GAIN_HOLD_MS = 1_800L

/**
 * "+N XP" que sobe contando até N e some sozinho (AC-TRE-25). Com Reduzir movimento mostra o valor final de uma vez.
 * Não tem som: a celebração que ele acompanha já toca o dela (e respeita o mudo).
 */
@Composable
fun XpGainToast(gain: XpGain, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val reduce = LocalReduceMotion.current
    var progress by remember(gain.id) { mutableFloatStateOf(if (reduce) 1f else 0f) }
    LaunchedEffect(gain.id, reduce) {
        if (!reduce) Animatable(0f).animateTo(1f, tween(GAIN_COUNT_MS)) { progress = value }
        delay(GAIN_HOLD_MS)
        onDone()
    }
    val shown = (gain.amount * progress).toInt()
    val pop = if (progress >= 1f) 1f else 0.8f + 0.2f * progress
    Box(modifier.fillMaxSize().padding(top = 64.dp), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier.testTag(XP_GAIN_TAG).graphicsLayer { scaleX = pop; scaleY = pop }
                .clip(RoundedCornerShape(24.dp)).background(colors.ink).padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(stringResource(Res.string.xp_gain, shown), style = ChessTier.type.action.copy(color = colors.background, fontSize = 22.sp), maxLines = 1)
        }
    }
}

/** Subir de nível (AC-TRE-25): mesma entrada das telas de fim (estouro, confete, jingle que respeita o mudo e o segundo plano). */
@Composable
fun LevelUpCelebration(levelUp: LevelUp, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val frame = rememberCelebration(CelebrationKind.TRAINING, cardCount = 1)
    val audit = LocalButtonTextAudit.current ?: {}
    Box(
        modifier.fillMaxSize().background(colors.ink.copy(alpha = 0.55f))
            .clickable(interactionSource = null, indication = null, enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        DiamondConfetti(Modifier.align(Alignment.TopCenter), frame.confetti, CelebrationKind.TRAINING.intensity)
        HardCard(
            Modifier.padding(horizontal = 24.dp, vertical = 16.dp).widthIn(max = 360.dp).fillMaxWidth()
                .heightIn(max = 560.dp).testTag(LEVEL_UP_TAG),
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Overline(stringResource(Res.string.level_up_overline), align = TextAlign.Center)
                Text(
                    stringResource(Res.string.level_up_title, levelUp.level),
                    modifier = Modifier.graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale },
                    style = ChessTier.type.characterName.copy(color = colors.good, fontSize = 52.sp, lineHeight = 56.sp),
                    textAlign = TextAlign.Center, maxLines = 1, onTextLayout = audit,
                )
                Text(
                    stringResource(Res.string.level_up_subtitle),
                    modifier = Modifier.graphicsLayer { alpha = frame.cards[0] },
                    style = ChessTier.type.speech.copy(color = colors.support), textAlign = TextAlign.Center, onTextLayout = audit,
                )
                Box(Modifier.padding(top = 10.dp)) {
                    DsButton(stringResource(Res.string.elo_celebration_continue), onContinue, Modifier.fillMaxWidth().testTag(LEVEL_UP_CONTINUE_TAG), primary = true)
                }
            }
        }
    }
}
