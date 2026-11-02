package app.chesstier

import androidx.compose.ui.window.ComposeUIViewController
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.createDefaultFacade
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

private val facade = createDefaultFacade()
private val scope = MainScope()

fun MainViewController() = ComposeUIViewController {
    ChessTierApp(facade = facade)
}.also {
    // Fora do composable: roda uma vez, não a cada recomposição.
    scope.launch { facade.initialize() }
}
