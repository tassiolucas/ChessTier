package app.chesstier.ui.lessons

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.resources.*
import app.chesstier.stars.Combo
import app.chesstier.stars.ComboTone
import app.chesstier.stars.StarReveal
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LocalAppMuted
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.rememberAppInForeground
import app.chesstier.ui.rememberSoundPlayer
import app.chesstier.stars.StarRule
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** [shown] of [total] stars lit; the rest are dim outlines. One accessible node ("2 de 3 estrelas"). */
@Composable
fun StarsRow(shown: Int, modifier: Modifier = Modifier, total: Int = StarRule.MAX, size: TextUnit = 22.sp) {
    val colors = ChessTier.colors
    val description = if (shown > 0) stringResource(Res.string.stars_a11y, shown, total) else stringResource(Res.string.stars_none_a11y)
    Row(modifier.semantics { contentDescription = description }, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val lit = i < shown
            Text(if (lit) "★" else "☆", fontSize = size, color = if (lit) colors.accent else colors.support, modifier = Modifier.alpha(if (lit) 1f else 0.6f))
        }
    }
}

/**
 * Stars of the completion screen, landing one by one with a rising tone (muted app or background: silent; Reduzir movimento: final picture at once).
 * Returns how many are lit now.
 */
@Composable
fun rememberStarReveal(stars: Int): Int {
    val reduce = LocalReduceMotion.current
    val muted by rememberUpdatedState(LocalAppMuted.current)
    val foreground by rememberUpdatedState(rememberAppInForeground())
    val player = rememberSoundPlayer()
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(stars, reduce) {
        if (reduce || stars <= 0) return@LaunchedEffect
        val start = androidx.compose.runtime.withFrameMillis { it }
        val end = StarReveal.endMs(stars) + 50
        while (elapsed < end) elapsed = androidx.compose.runtime.withFrameMillis { it } - start
    }
    val shown = StarReveal.shown(stars, elapsed, reduce)
    LaunchedEffect(shown) {
        if (shown > 0 && !reduce && !muted && foreground) runCatching { player.play(ComboTone.wav(shown + 2)) }
    }
    return shown
}

/** The "x3" chip: appears from x2, pops on each hit (static with Reduzir movimento), and plays a rising tone plus a short tick. */
@Composable
fun ComboBadge(combo: Combo, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val reduce = LocalReduceMotion.current
    val muted by rememberUpdatedState(LocalAppMuted.current)
    val foreground by rememberUpdatedState(rememberAppInForeground())
    val player = rememberSoundPlayer()
    val haptics = LocalHapticFeedback.current
    val pop = remember { Animatable(1f) }
    LaunchedEffect(combo.streak) {
        if (combo.streak < 1) return@LaunchedEffect
        runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        if (!muted && foreground) runCatching { player.play(ComboTone.wav(combo.streak)) }
        if (!reduce && combo.visible) { pop.snapTo(1.35f); pop.animateTo(1f) }
    }
    val label = combo.label ?: return
    val description = stringResource(Res.string.combo_a11y, combo.streak)
    Text(
        label,
        modifier.semantics { contentDescription = description }.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.padding(horizontal = 8.dp, vertical = 2.dp),
        style = ChessTier.type.plate.copy(fontSize = 14.sp), color = colors.accent,
    )
}

/** "Lance brilhante!" for a moment after [seq] changes; it stays up for the same time with Reduzir movimento (no animation involved). */
@Composable
fun BrilliantBanner(seq: Int?, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(seq) {
        if (seq == null) return@LaunchedEffect
        visible = true; delay(BRILLIANT_MS); visible = false
    }
    if (visible) Text(stringResource(Res.string.brilliant_move), modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = ChessTier.type.plate.copy(fontSize = 14.sp), color = ChessTier.colors.accent)
}

private const val BRILLIANT_MS = 1_800L
