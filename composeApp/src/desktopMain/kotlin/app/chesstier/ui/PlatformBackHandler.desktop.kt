package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState

private val enabledHandlers = mutableListOf<() -> Unit>()

/**
 * Desktop has no system Back; the enabled handlers are kept here only so tests can press "Voltar". Like on Android, the
 * last one enabled wins, and closing it gives Back to the one below; assigning null clears them all (test setup).
 */
internal var desktopBackHandler: (() -> Unit)?
    get() = enabledHandlers.lastOrNull()
    set(value) { enabledHandlers.clear(); if (value != null) enabledHandlers += value }

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val current = rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val handler: () -> Unit = { current.value() }
        if (enabled) enabledHandlers += handler
        onDispose { enabledHandlers.remove(handler) }
    }
}
