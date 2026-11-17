package app.chesstier.ui

import androidx.compose.runtime.Composable

/** While [enabled] and on screen, hides the system bars (immersive mode, #397). No-op where the platform has none. */
@Composable
expect fun ImmersiveEffect(enabled: Boolean)
