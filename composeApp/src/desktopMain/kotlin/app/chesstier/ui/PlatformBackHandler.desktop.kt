package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState

/** Desktop has no system Back; the enabled handler is kept here only so tests can press "Voltar". */
internal var desktopBackHandler: (() -> Unit)? = null

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val current = rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val handler: () -> Unit = { current.value() }
        if (enabled) desktopBackHandler = handler
        onDispose { if (desktopBackHandler === handler) desktopBackHandler = null }
    }
}
