package app.chesstier

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.chesstier.platform.FileCrashStore
import app.chesstier.platform.PreviousCrash
import app.chesstier.platform.installCrashHandlers
import app.chesstier.ui.PreviousCrashScreen
import app.chesstier.platform.logError
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.createDefaultFacade
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import platform.UIKit.UIPasteboard

private const val TAG = "ChessTier/iOS"

// Exceção da inicialização em segundo plano: vai para o log em vez de derrubar o app inteiro (AC-REL-14).
private val scope = MainScope() + CoroutineExceptionHandler { _, e -> logError("inicialização do facade falhou", e, TAG) }

fun MainViewController() = run {
    // Primeiro de tudo: um crash em qualquer coisa abaixo (facade, Compose) já sai registrado.
    installCrashHandlers()
    // Lido antes de qualquer coisa nova poder gravar: o arquivo é do crash da abertura anterior.
    val previous = PreviousCrash(FileCrashStore())
    val facade = createDefaultFacade()
    ComposeUIViewController {
        var showCrash by remember { mutableStateOf(previous.report != null) }
        val report = previous.report
        if (showCrash && report != null) PreviousCrashScreen(report, onCopy = { UIPasteboard.generalPasteboard.string = it }) { previous.dismiss(); showCrash = false }
        else ChessTierApp(facade = facade)
    }.also {
        // Fora do composable: roda uma vez, não a cada recomposição.
        scope.launch { facade.initialize() }
    }
}
