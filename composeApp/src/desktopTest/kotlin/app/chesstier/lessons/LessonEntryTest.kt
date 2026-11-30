package app.chesstier.lessons

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.data.PlayerProfile
import app.chesstier.home.HomeUiState
import app.chesstier.journey.JourneyProgress
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import app.chesstier.ui.map.LessonsMapScreen
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.jetbrains.skia.EncodedImageFormat

/** Início and Aulas entries to the trail (#237): taps reach the trail, and an unmet Sarah looks different from a met one. */
class LessonEntryTest {
    private val density = 2.5f
    private val width = (412 * density).toInt()
    private val height = (800 * density).toInt()
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun settle(scene: ImageComposeScene): ByteArray {
        var image = scene.render(0)
        for (frame in 1..20) {
            Thread.sleep(30)
            image.close()
            image = scene.render(frame * 30_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        return bytes
    }

    private fun tap(scene: ImageComposeScene, xDp: Float, yDp: Float) {
        val at = Offset(xDp * density, yDp * density)
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    private fun mapScene(trail: LessonProgress, night: Boolean = false, onOpenLessons: () -> Unit = {}) =
        ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { LessonsMapScreen(JourneyProgress(), onOpenLessons, trail = trail) } }
        }

    private fun homeScene(trail: LessonProgress, night: Boolean = false, onOpenLessons: () -> Unit = {}): ImageComposeScene {
        val state = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 300), JourneyProgress(), null, trail)
        return ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { HomeHubContent(state, HomeHubActions({}, onOpenLessons, {}, {})) } }
        }
    }

    @Test
    fun tappingTheMapCardOpensTheLessons() {
        var opened = 0
        val scene = mapScene(LessonProgress(completed = 4)) { opened++ }
        try {
            settle(scene)
            tap(scene, 200f, 100f) // locked neighbourhood at the top: nothing happens
            assertEquals(0, opened)
            tap(scene, 220f, 740f) // inside the card of the current neighbourhood (bottom of the reversed list)
            assertEquals(1, opened)
        } finally {
            scene.close()
        }
    }

    @Test
    fun tappingTheHomeChapterCardOpensTheLessons() {
        var opened = 0
        val scene = homeScene(LessonProgress(completed = 4)) { opened++ }
        try {
            settle(scene)
            tap(scene, 200f, 190f)
            assertEquals(1, opened)
        } finally {
            scene.close()
        }
    }

    @Test
    fun metAndUnmetSarahLookDifferentOnHomeAndMapInDayAndNight() {
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            val shots = listOf("home" to { t: LessonProgress, n: Boolean, f: () -> Unit -> homeScene(t, n, f) }, "map" to { t: LessonProgress, n: Boolean, f: () -> Unit -> mapScene(t, n, f) }).map { (name, make) ->
                val unmet = make(LessonProgress(completed = 4), night) {}
                val met = make(LessonProgress(completed = TutorLessons.STOPS), night) {}
                try {
                    val a = settle(unmet)
                    val b = settle(met)
                    File(out, "trail-entry-$name-unmet-$tag.png").writeBytes(a)
                    File(out, "trail-entry-$name-met-$tag.png").writeBytes(b)
                    a.contentEquals(b)
                } finally {
                    unmet.close()
                    met.close()
                }
            }
            assertFalse(shots.any { it }, "unmet and met Sarah rendered the same ($tag)")
        }
    }
}
