package app.chesstier

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.createDefaultFacade
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import kotlinx.coroutines.runBlocking

/** Versão de PC com o simulador: `./gradlew :composeApp:run`. */
fun main() {
    val facade = createDefaultFacade()
    runBlocking { facade.initialize() }
    val appIcon = BitmapPainter(useResource("app_icon.png", ::loadImageBitmap))
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "ChessTier",
            icon = appIcon,
            state = rememberWindowState(width = 430.dp, height = 900.dp),
            // Dev Mode on the development desktop: Ctrl+Shift+D asks to turn it on.
            onKeyEvent = { e ->
                val hit = e.type == KeyEventType.KeyDown && e.isCtrlPressed && e.isShiftPressed && e.key == Key.D
                if (hit) facade.onDevShake()
                hit
            },
        ) {
            ChessTierApp(facade)
        }
    }
}
