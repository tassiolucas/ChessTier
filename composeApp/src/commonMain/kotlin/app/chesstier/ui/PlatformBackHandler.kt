package app.chesstier.ui

import androidx.compose.runtime.Composable

/** Intercepts the system back gesture/button while [enabled]. No-op where the platform has none. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
