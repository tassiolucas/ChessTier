package app.chesstier.lessons

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.map.LessonsMapScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Floor 2 on the Aulas map (#290): Raffi's card opens his lessons only once Sarah's exam is won. */
class Floor2MapTest {
    private val density = 2.5f
    private val width = (412 * density).toInt()
    private val height = (800 * density).toInt()

    private fun tap(scene: ImageComposeScene, xDp: Float, yDp: Float) {
        val at = Offset(xDp * density, yDp * density)
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    private fun settle(scene: ImageComposeScene) {
        for (frame in 0..10) { Thread.sleep(30); scene.render(frame * 30_000_000L).close() }
    }

    /** Taps a column of the screen top to bottom and reports every tutor the map tried to open. */
    private fun sweep(journey: JourneyProgress): Pair<Int, List<String>> {
        var sarah = 0
        val tutors = mutableListOf<String>()
        val scene = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme { PaperBackground { LessonsMapScreen(journey, { sarah++ }, onOpenTutor = { tutors += it }) } }
        }
        try {
            settle(scene)
            for (y in 160..780 step 20) tap(scene, 220f, y.toFloat())
        } finally {
            scene.close()
        }
        return sarah to tutors
    }

    @Test fun lockedFloor2NeverOpensRaffi() {
        val (_, tutors) = sweep(JourneyProgress())
        assertTrue(tutors.isEmpty(), "opened $tutors")
    }

    @Test fun releasedFloor2CardOpensRaffisLessons() {
        val released = JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(10) { FloorProgress.Locked })
        val (sarah, tutors) = sweep(released)
        assertEquals(0, sarah)
        assertTrue(tutors.isNotEmpty() && tutors.all { it == "raffi" }, "opened $tutors")
    }
}
