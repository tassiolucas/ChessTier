package app.chesstier

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.journey.Roster
import androidx.compose.ui.graphics.toArgb
import app.chesstier.ui.DayColors
import app.chesstier.ui.map.LessonsMapScreen
import app.chesstier.ui.map.insigniaColor
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Renders the map in day and night (build/screenshots) and checks its scroll behaviour. */
class MapScreenTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val HAIRLINE_PX = (2 * density).toInt()

    private fun journeyAt(vararg head: FloorProgress) =
        JourneyProgress(head.toList() + List(12 - head.size) { FloorProgress.Locked })

    private val sample = journeyAt(FloorProgress.Won, FloorProgress.Unlocked)

    private fun settle(scene: ImageComposeScene, frames: Int = 30): ByteArray {
        var image = scene.render(0)
        for (frame in 1..frames) {
            Thread.sleep(30)
            val next = scene.render(frame * 30_000_000L)
            image.close()
            image = next
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        return bytes
    }

    private fun shoot(name: String, night: Boolean, journey: JourneyProgress): ByteArray {
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (800 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { LessonsMapScreen(journey, onOpenLessons = {}) } }
        }
        val bytes = settle(scene)
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun rendersInDayAndNight() {
        val day = shoot("map-day", night = false, journey = sample)
        val night = shoot("map-night", night = true, journey = sample)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }

    @Test
    fun opensOnTheCurrentStop() {
        var list: LazyListState? = null
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (400 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme { LessonsMapScreen(journeyAt(*Array(5) { FloorProgress.Won }, FloorProgress.Unlocked), {}, onListState = { list = it }) }
        }
        settle(scene)
        scene.close()
        // Current is floor 6 (key 6); the list opens on it with the previous stop still in view.
        val visibleFloors = list?.layoutInfo?.visibleItemsInfo?.map { it.key }.orEmpty()
        assertTrue(6 in visibleFloors && 5 in visibleFloors, "visible floors: $visibleFloors")
    }

    @Test
    fun scrollSurvivesSwitchingTabAndComingBack() {
        var list: LazyListState? = null
        var onMap by mutableStateOf(true)
        var scrollTo by mutableStateOf<Int?>(null)
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (400 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            val holder = rememberSaveableStateHolder()
            ChessTierTheme {
                holder.SaveableStateProvider(if (onMap) "map" else "other") {
                    if (onMap) LessonsMapScreen(sample, {}, onListState = { list = it })
                    LaunchedEffect(scrollTo, list) { scrollTo?.let { list?.scrollToItem(it) } }
                }
            }
        }
        settle(scene, 10)
        scrollTo = 4
        settle(scene, 10)
        assertEquals(4, list?.firstVisibleItemIndex)
        onMap = false
        settle(scene, 10)
        scrollTo = null
        onMap = true
        settle(scene, 10)
        scene.close()
        assertEquals(4, list?.firstVisibleItemIndex)
    }

    private fun isInk(pixel: Int, ink: Int): Boolean =
        listOf(0, 8, 16).all { shift -> kotlin.math.abs(((pixel shr shift) and 0xFF) - ((ink shr shift) and 0xFF)) <= 12 }

    @Test
    fun insigniaFollowsTheOpponentAndDayNight() {
        val sarah = Roster.byId("sarah")!!
        val raffi = Roster.byId("raffi")!!
        assertNotEquals(insigniaColor(sarah, night = false), insigniaColor(raffi, night = false))
        assertNotEquals(insigniaColor(sarah, night = false), insigniaColor(sarah, night = true))
    }

    @Test
    fun lessonsRunUpToTheHeaderRule() {
        var list: LazyListState? = null
        var toTop by mutableStateOf(false)
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (800 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) { PaperBackground { LessonsMapScreen(sample, {}, onListState = { list = it }) } }
            LaunchedEffect(toTop, list) { if (toTop) list?.scrollToItem(11) }
        }
        settle(scene, 5)
        toTop = true
        settle(scene, 5)
        var image = scene.render(1_000_000_000L)
        val bitmap = Bitmap.makeFromImage(image)
        image.close()
        scene.close()
        val x = (40 * density).toInt()
        val ink = DayColors.ink.toArgb()
        // The header rule is the first full-width ink row; the thread must start right under it, with no gap.
        val rule = (0 until bitmap.height).first { isInk(bitmap.getColor(5, it), ink) }
        val below = (HAIRLINE_PX..HAIRLINE_PX + 6).map { rule + it }
        assertTrue(below.all { isInk(bitmap.getColor(x, it), ink) }, "trail broken under the header rule at row $rule")
    }
}
