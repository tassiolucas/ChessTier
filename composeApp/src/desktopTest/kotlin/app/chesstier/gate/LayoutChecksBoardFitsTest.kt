package app.chesstier.gate

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AC-LAY-01 (docs/aceite/layout.md), #832: the gate flags a landscape board taller than the screen. */
class LayoutChecksBoardFitsTest {
    private val root = Rect(0f, 0f, 800f, 360f)

    @Test
    fun `AC-LAY-01 a board as tall as the screen fits`() =
        assertEquals(emptyList(), LayoutChecks.boardFits(listOf(Rect(0f, 0f, 360f, 360f)), root))

    @Test
    fun `AC-LAY-01 a board that passes the bottom of the screen is reported`() {
        val p = LayoutChecks.boardFits(listOf(Rect(0f, 20f, 340f, 380f)), root)
        assertTrue(p.single().contains("passa da altura da tela"), p.toString())
    }

    @Test
    fun `AC-LAY-01 only the last drawn board counts`() =
        assertEquals(emptyList(), LayoutChecks.boardFits(listOf(Rect(0f, 0f, 400f, 400f), Rect(0f, 0f, 360f, 360f)), root))
}
