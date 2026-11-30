package app.chesstier.intro

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.intro.IntroFrame
import kotlin.test.Test
import kotlin.test.assertEquals

/** The single challenge button (full width) must ignore taps until they have fully risen, and work on the final frame. */
class IntroChoicesGatingTest {
    private val density = 2.5f
    private val width = (412 * density).toInt()
    private val height = (892 * density).toInt()
    private val sarah = checkNotNull(Roster.byId("sarah"))

    private fun tapButtonTwice(atMs: Long): Int {
        var challenge = 0
        val scene = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) {
                PaperBackground {
                    IntroFrame(sarah, IntroTimeline().stateAt(atMs), false, { challenge++ })
                }
            }
        }
        try {
            scene.render(0).close()
            val y = height - 16f * density - 24f * density
            for (x in listOf(width * 0.25f, width * 0.75f)) {
                val p = Offset(x, y)
                scene.sendPointerEvent(PointerEventType.Move, p)
                scene.sendPointerEvent(PointerEventType.Press, p)
                scene.sendPointerEvent(PointerEventType.Release, p)
                scene.render(50_000_000L).close()
            }
        } finally {
            scene.close()
        }
        return challenge
    }

    @Test
    fun tapsBeforeTheChoicesAreFullyRisenDoNothing() {
        assertEquals(0, tapButtonTwice(0))
        assertEquals(0, tapButtonTwice(3500))
    }

    @Test
    fun tapsOnTheFinalFrameFireOnEveryPartOfTheFullWidthButton() {
        assertEquals(2, tapButtonTwice(4000))
    }
}
