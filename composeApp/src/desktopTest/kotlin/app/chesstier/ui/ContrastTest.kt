package app.chesstier.ui

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class ContrastTest {
    @Test fun blackOnWhiteIs21() = assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)
    @Test fun sameColorIs1() = assertEquals(1.0, contrastRatio(Color.Red, Color.Red), 0.001)
}
