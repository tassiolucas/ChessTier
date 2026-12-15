package app.chesstier

import java.io.File
import kotlin.test.Test
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.assertFailsWith
import kotlin.test.assertEquals

/** Guarda do helper `runScreenTest`: nenhum teste de tela volta a chamar `runComposeUiTest` direto (e ficar com o limite fixo de 60 s do Compose 1.8+). */
@androidx.compose.ui.test.ExperimentalTestApi
class ScreenTestEntryPointTest {
    @Test fun noTestCallsRunComposeUiTestDirectly() {
        val offenders = File("src/desktopTest/kotlin").walkTopDown()
            .filter { it.extension == "kt" && it.name != "ScreenTest.kt" && it.name != "ScreenTestEntryPointTest.kt" }
            .filter { f -> f.readLines().any { Regex("\\brunComposeUiTest\\b").containsMatchIn(it) } }
            .map { it.name }.toList()
        assertEquals(emptyList(), offenders, "use runScreenTest (ScreenTest.kt) em vez de runComposeUiTest")
    }

    /** Corpo de 62 s (runner lento do CI): o padrão do Compose corta em 60 s; o helper deixa passar. */
    @Test fun aScreenTestPast60SecondsIsNotCutByTheComposeDefault() {
        runScreenTest { Thread.sleep(62_000) }
    }

    /** Lado vermelho da prova: sem o helper o mesmo corpo cai com "After waiting for 1m". Só liga com SCREEN_TIMEOUT_RED=1 (gasta 60 s). */
    @Test fun theComposeDefaultStillCutsAt60Seconds() {
        org.junit.Assume.assumeTrue(System.getenv("SCREEN_TIMEOUT_RED") == "1")
        assertFailsWith<Throwable> { runComposeUiTest { Thread.sleep(62_000) } }
    }
}
