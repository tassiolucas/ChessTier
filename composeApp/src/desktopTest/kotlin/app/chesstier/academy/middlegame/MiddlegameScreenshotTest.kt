package app.chesstier.academy.middlegame

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Screen 6g and one lesson, day and night. Prints go to build/screenshots. */
class MiddlegameScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean, content: @Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun areaAndLessonRenderInDayAndNight() {
        val progress = MiddlegameProgressStore(InMemoryKeyValueStore()).also { it.markDone("fund-open-file") }
        val list: @Composable () -> Unit = { MiddlegameScreen(progress, onOpenSection = {}) }
        val lesson: @Composable () -> Unit = { MiddlegameLessonScreen(MiddlegameCatalog.lessons.first { it.id == "struct-carlsbad" }, onFinished = {}) }
        val listDay = shoot("academy-middlegame-day", false, list)
        val listNight = shoot("academy-middlegame-night", true, list)
        val lessonDay = shoot("academy-middlegame-lesson-day", false, lesson)
        val lessonNight = shoot("academy-middlegame-lesson-night", true, lesson)
        assertTrue(listDay.isNotEmpty() && lessonDay.isNotEmpty())
        assertFalse(listDay.contentEquals(listNight))
        assertFalse(lessonDay.contentEquals(lessonNight))
    }
}
