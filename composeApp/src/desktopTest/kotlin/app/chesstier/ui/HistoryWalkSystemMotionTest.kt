package app.chesstier.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test

/**
 * AC-REV-09 (#773): "remover animações" mudado com o app aberto vale no salto seguinte, sem reabrir o app.
 * O leitor do sistema é consultado a cada salto, não só ao iniciar o app.
 */
@OptIn(ExperimentalTestApi::class)
class HistoryWalkSystemMotionTest {
    private var lastShown = -1

    @Composable
    private fun Harness(target: Int, systemReduced: () -> Boolean) {
        CompositionLocalProvider(LocalReduceMotion provides false, LocalReduceMotionNow provides systemReduced) {
            val walk = rememberHistoryWalk(target, resetKey = "game")
            lastShown = walk.shown
            Text(walk.shown.toString(), Modifier.testTag("shown"))
        }
    }

    @Test
    fun AC_REV_09_system_setting_changed_while_open_makes_next_jump_direct() = runComposeUiTest {
        mainClock.autoAdvance = false
        var reduced = false
        var target by mutableIntStateOf(0)
        setContent { Harness(target) { reduced } }

        // Animações ligadas: o salto 0 -> 30 passa pelos lances do caminho, não chega de uma vez.
        target = 30
        waitForIdle()
        mainClock.advanceTimeBy(32)
        check(lastShown in 1..29) { "com animação, o salto não pode ser direto: ${lastShown}" }
        mainClock.advanceTimeBy(5_000)
        onNodeWithTag("shown").assertTextEquals("30")

        // O usuário liga "remover animações" com o app aberto; o salto seguinte vai direto.
        reduced = true
        target = 0
        waitForIdle()
        mainClock.advanceTimeBy(32)
        onNodeWithTag("shown").assertTextEquals("0")
    }
}
