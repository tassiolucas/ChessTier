package app.chesstier.ui.kit

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Alvo de toque mínimo de 48 dp (WCAG 2.5.8 / Material). Não há id AC-… no livro de aceite para este critério;
 * o critério é o do Gestor (PR de alvos 48 dp) e o mesmo limite é imposto a todas as telas pelo gate de prints
 * (`LayoutChecks.MIN_TOUCH_DP`).
 */
@OptIn(ExperimentalTestApi::class)
class TouchTargetTest {
    @Test fun kitMinimumTouchTargetIs48dp() = assertEquals(48.dp, MIN_TOUCH_TARGET)

    @Test fun shortDsButtonIsAtLeast48dpTall() = runSkikoComposeUiTest(density = Density(1f)) {
        setContent { ChessTierTheme { DsButton("Ok", onClick = {}) } }
        val h = onNodeWithText("Ok").fetchSemanticsNode().size.height
        assertTrue(h >= 48, "DsButton tem ${h}dp de altura, mínimo 48dp")
    }
}
