package app.chesstier.lessons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonsContent
import app.chesstier.ui.lessons.LessonRow
import app.chesstier.ui.lessons.LessonRowKind
import app.chesstier.ui.lessons.LessonRowState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** TutorLessons screen (board 2i) and "Linha da trilha" component: taps and day/night screenshots. */
class LessonsScreenTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val width = (412 * density).toInt()

    /** Stop 5 is the current one: four stops done. */
    private val inProgress = LessonProgress(completed = 4)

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

    private fun tapRow(state: LessonRowState): Int {
        var taps = 0
        val scene = ImageComposeScene(width, (96 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) {
                PaperBackground {
                    LessonRow(5, "Quanto vale cada peça", "partida curta", LessonLevel.EASY, state, LessonRowKind.Game, "Jogar", { taps++ })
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
    fun tappingTheCurrentRowOpensIt() = assertEquals(1, tapRow(LessonRowState.Current))

    @Test
    fun tappingLockedRowDoesNothing() = assertEquals(0, tapRow(LessonRowState.Locked))

    @Test
    fun tappingDoneRowOpensItToReplay() = assertEquals(1, tapRow(LessonRowState.Done))

    @Test
    fun doneAndCurrentStopsOpenButLockedOnesDoNot() = assertEquals((1..5).toSet(), openedStops(inProgress))

    // Dev Mode shows the whole trail as done, so every stop opens.
    @Test
    fun withEveryStopReleasedAllOfThemOpen() = assertEquals((1..TutorLessons.STOPS).toSet(), openedStops(LessonProgress(completed = TutorLessons.STOPS)))

    private fun openedStops(progress: LessonProgress): Set<Int> {
        val opened = mutableListOf<Int>()
        val height = (4000 * density).toInt() // tall enough for every row, so nothing scrolls
        val scene = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) {
                PaperBackground { LessonsContent(TutorLessons.SARAH, progress, { opened += it.number }, {}) }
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

    /** Full board 2i is ~1838dp tall; capture the whole content, not a viewport. */
    private val captureHeightDp = 1838

    private fun shoot(name: String, night: Boolean): ByteArray {
        val scene = ImageComposeScene(width, (captureHeightDp * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { LessonsContent(TutorLessons.SARAH, inProgress, {}, {}) } }
        }
        val bytes = try { settle(scene) } finally { scene.close() }
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    /** First y (px) where a tap opens a stop, scanning the capture top to bottom; null if none does. */
    private fun firstOpenY(night: Boolean): Pair<Float, Int>? {
        var hit: Pair<Float, Int>? = null
        val height = (captureHeightDp * density).toInt()
        val scene = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { LessonsContent(TutorLessons.SARAH, inProgress, { s -> if (hit == null) hit = currentY to s.number }, {}) }
            }
        }
        try {
            settle(scene)
            var y = 4f
            while (y < height && hit == null) { currentY = y; tap(scene, width / 2f, y); y += 12f }
        } finally {
            scene.close()
        }
        return hit
    }

    private var currentY = 0f

    /** Last row (px) holding anything other than the background, read from the saved PNG. */
    private fun lastContentRow(png: ByteArray): Pair<Int, Int> {
        val bmp = org.jetbrains.skia.Bitmap.makeFromImage(org.jetbrains.skia.Image.makeFromEncoded(png))
        val bg = bmp.getColor(2, bmp.height - 1)
        for (y in bmp.height - 1 downTo 0) {
            for (x in 0 until bmp.width step 4) if (bmp.getColor(x, y) != bg) return y to bmp.height
        }
        return 0 to bmp.height
    }

    @Test
    fun lessonsInProgressInDayAndNight() {
        for (night in listOf(false, true)) {
            val png = shoot(if (night) "trail-night" else "trail-day", night)
            val (last, h) = lastContentRow(png)
            assertTrue(last < h - 8, "capture is cut: content runs to the bottom edge ($last of $h px)")
            val open = firstOpenY(night)
            assertNotEquals(null, open, "no stop is reachable inside the capture")
            assertEquals(5, open!!.second, "the current stop (5, Jogar) must be inside the capture")
        }
        assertNotEquals(shoot("trail-day", false).toList(), shoot("trail-night", true).toList())
    }

    /** Renders one row alone on the paper background and returns the decoded pixels. */
    private fun rowBitmap(state: LessonRowState, night: Boolean = false): org.jetbrains.skia.Bitmap {
        val scene = ImageComposeScene(width, (96 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Box(Modifier.padding(16.dp)) {
                        LessonRow(5, "Quanto vale cada peça", "partida curta", LessonLevel.EASY, state, LessonRowKind.Game, "Jogar", {})
                    }
                }
            }
        }
        val png = try { settle(scene) } finally { scene.close() }
        return org.jetbrains.skia.Bitmap.makeFromImage(org.jetbrains.skia.Image.makeFromEncoded(png))
    }

    // Review 2026-11-16: the locked row was a dotted outline, too noisy. It is now a grey disabled card.
    private val pad = (16 * density).toInt()

    @Test
    fun lockedRowHasASolidBorderNotADashedOne() {
        val bmp = rowBitmap(LessonRowState.Locked)
        val y = pad + (1 * density).toInt()
        val colors = (pad + 4 until width - pad - 4).map { bmp.getColor(it, y) }.toSet()
        assertEquals(1, colors.size, "top border has gaps (dashed): $colors")
    }

    @Test
    fun lockedRowIsAGreyFilledCardDistinctFromPaperAndEnabledCards() {
        val inside = { state: LessonRowState -> rowBitmap(state).getColor(pad + (8 * density).toInt(), pad + (8 * density).toInt()) }
        val bmp = rowBitmap(LessonRowState.Locked)
        val paper = bmp.getColor(2, bmp.height - 1)
        val locked = inside(LessonRowState.Locked)
        assertNotEquals(paper, locked, "locked card has no fill")
        assertNotEquals(inside(LessonRowState.Current), locked, "locked card looks like an enabled one")
    }

    /** Height (px) of everything that is not paper along the vertical line at the card centre. */
    private fun inkExtent(state: LessonRowState): Int {
        val bmp = rowBitmap(state)
        val paper = bmp.getColor(2, bmp.height - 1)
        val x = width / 2
        return (0 until bmp.height).count { bmp.getColor(x, it) != paper }
    }

    @Test
    fun lockedRowHasNoFlatShadowButEnabledRowsDo() {
        val shadow = (5 * density).toInt() / 2
        assertTrue(inkExtent(LessonRowState.Current) - inkExtent(LessonRowState.Locked) >= shadow, "locked must be flatter than the enabled card")
    }
}
