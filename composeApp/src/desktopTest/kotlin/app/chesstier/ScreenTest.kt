package app.chesstier

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Único ponto de entrada dos testes de tela do desktopTest (regra: nenhum teste chama `runComposeUiTest` direto; `ScreenTestEntryPointTest` confere).
 *
 * O Compose 1.8+ impõe 60 s por teste ao `runComposeUiTest` (UncompletedCoroutinesError "After waiting for 1m"). Os testes de tela longos
 * (liçao inteira, replay, treino) passam disso no runner do CI, que é bem mais lento que o PC, sem estar travados. Este limite de
 * [SCREEN_TEST_TIMEOUT] cobre o trabalho legítimo; um travamento de verdade continua falhando aqui em 5 min e, por trás, o vigia por teste do
 * build (`-PperTestTimeoutSec`, composeApp/build.gradle.kts) mata o executor. Nada é pulado nem tem espera infinita.
 */
@OptIn(ExperimentalTestApi::class)
fun runScreenTest(testTimeout: Duration = SCREEN_TEST_TIMEOUT, block: ComposeUiTest.() -> Unit) = runComposeUiTest(testTimeout = testTimeout, block = block)

val SCREEN_TEST_TIMEOUT: Duration = 5.minutes
