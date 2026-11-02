package app.chesster

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.chesster.ui.ChessTerApp
import app.chesster.ui.createDefaultFacade
import kotlinx.coroutines.runBlocking

/** Versão de PC com o simulador: `./gradlew :composeApp:run`. */
fun main() {
    val facade = createDefaultFacade()
    runBlocking { facade.initialize() }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "ChessTer",
            state = rememberWindowState(width = 430.dp, height = 900.dp),
        ) {
            ChessTerApp(facade)
        }
    }
}
