package app.chesstier.trail

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.trail.TrailContent
import app.chesstier.ui.trail.TrailRow
import app.chesstier.ui.trail.TrailRowKind
import app.chesstier.ui.trail.TrailRowState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Trail screen (board 2i) and "Linha da trilha" component: taps and day/night screenshots. */
class TrailScreenTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val width = (412 * density).toInt()

    /** Stop 5 is the current one: four stops done. */
    private val inProgress = TrailProgress(completed = 4)

    private fun settle(scene: ImageComposeScene): ByteArray {
        var image = scene.render(0)
        for (frame in 1..30) {
            Thread.sleep(30)
            image.close()
            image = scene.render(frame * 30_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        return bytes
    }

    private fun tap(scene: ImageComposeScene, x: Float, y: Float) {
        scene.sendPointerEvent(PointerEventType.Move, Offset(x, y))
        scene.sendPointerEvent(PointerEventType.Press, Offset(x, y))
        scene.sendPointerEvent(PointerEventType.Release, Offset(x, y))
    }

    private fun tapRow(state: TrailRowState): Int {
        var taps = 0
        val scene = ImageComposeScene(width, (96 * density).toInt(), Density(density)) {
            ChessTierTheme(night = false) {
                PaperBackground {
                    TrailRow(5, "Zé do pipoca", "partida curta", StopLevel.EASY, state, TrailRowKind.Game, "Jogar", { taps++ })
                }
            }
        }
        try {
            settle(scene)
            tap(scene, width / 2f, 20f)
            settle(scene)
        } finally {
            scene.close()
        }
        return taps
    }

    @Test
    fun tappingTheCurrentRowOpensIt() = assertEquals(1, tapRow(TrailRowState.Current))

    @Test
    fun tappingLockedRowDoesNothing() = assertEquals(0, tapRow(TrailRowState.Locked))

    @Test
    fun tappingDoneRowOpensItToReplay() = assertEquals(1, tapRow(TrailRowState.Done))

    @Test
    fun doneAndCurrentStopsOpenButLockedOnesDoNot() = assertEquals((1..5).toSet(), openedStops(inProgress))

    // Dev Mode shows the whole trail as done, so every stop opens.
    @Test
    fun withEveryStopReleasedAllOfThemOpen() = assertEquals((1..Trail.STOPS).toSet(), openedStops(TrailProgress(completed = Trail.STOPS)))

    private fun openedStops(progress: TrailProgress): Set<Int> {
        val opened = mutableListOf<Int>()
        val height = (4000 * density).toInt() // tall enough for every row, so nothing scrolls
        val scene = ImageComposeScene(width, height, Density(density)) {
            ChessTierTheme(night = false) {
                PaperBackground { TrailContent(Trail.SARAH, progress, { opened += it.number }, {}) }
            }
        }
        try {
            settle(scene)
            var y = 4f
            while (y < height) { tap(scene, width / 2f, y); y += 12f }
            settle(scene)
        } finally {
            scene.close()
        }
        return opened.toSet()
    }

    private fun shoot(name: String, night: Boolean): ByteArray {
        val scene = ImageComposeScene(width, (892 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { TrailContent(Trail.SARAH, inProgress, {}, {}) } }
        }
        val bytes = try { settle(scene) } finally { scene.close() }
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun trailInProgressInDayAndNight() {
        val day = shoot("trail-day", night = false)
        val night = shoot("trail-night", night = true)
        assertTrue(day.size > 20_000, "day screenshot looks empty")
        assertNotEquals(day.toList(), night.toList())
    }
}
