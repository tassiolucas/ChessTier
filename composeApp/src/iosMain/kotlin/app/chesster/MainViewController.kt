package app.chesster

import androidx.compose.ui.window.ComposeUIViewController
import app.chesster.ui.ChessTerApp
import app.chesster.ui.createDefaultFacade
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

private val facade = createDefaultFacade()
private val scope = MainScope()

fun MainViewController() = ComposeUIViewController {
    scope.launch { facade.initialize() }
    ChessTerApp(facade = facade)
}
