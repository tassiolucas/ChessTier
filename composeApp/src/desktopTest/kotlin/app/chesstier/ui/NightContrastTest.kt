package app.chesstier.ui

import androidx.compose.ui.graphics.Color
import app.chesstier.academy.openings.DrillFrame
import kotlin.test.Test
import kotlin.test.assertTrue

/** Night-mode sweep (#419): text needs 4.5:1 (WCAG AA), non-text frames 3:1. */
class NightContrastTest {
    private val n = NightColors
    private fun assertAtLeast(min: Double, fg: Color, bg: Color, what: String) {
        val r = contrastRatio(fg, bg)
        assertTrue(r >= min, "$what: contrast ${"%.2f".format(r)} < $min")
    }

    @Test fun textTokensReadOnBothNightSurfaces() {
        for (surface in listOf(n.background, n.bubble)) {
            assertAtLeast(4.5, n.ink, surface, "ink")
            assertAtLeast(4.5, n.support, surface, "support")
            assertAtLeast(4.5, n.accent, surface, "accent")
        }
    }

    @Test fun primaryButtonLabelReadsOnAccent() = assertAtLeast(4.5, n.background, n.accent, "onPrimary")

    @Test fun drillGreenFrameIsVisibleOnNightCard() = assertAtLeast(3.0, DrillFrame.green(true), n.bubble, "drill green")

    @Test fun drillRedFrameIsVisibleOnNightCard() = assertAtLeast(3.0, DrillFrame.red(true), n.bubble, "drill red")
}
