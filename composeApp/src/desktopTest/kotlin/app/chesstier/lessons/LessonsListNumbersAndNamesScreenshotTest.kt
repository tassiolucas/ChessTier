package app.chesstier.lessons

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonsContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #548 prints: the lessons list shows the number and the lesson name (no "lição N"), 360×640, day/night, font 1.0 and 1.3. */
class LessonsListNumbersAndNamesScreenshotTest {
    private val out = File("build/screenshots/548").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean, font: Float): ByteArray {
        val density = 2f
        val scene = ImageComposeScene((360 * density).toInt(), (640 * density).toInt(), Density(density, font), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { LessonsContent(TutorLessons.SARAH, LessonProgress(completed = 2, firstSteps = true), {}, {}, onOpenFirstSteps = {}) }
            }
        }
        var image = scene.render(0)
        for (f in 1..10) { Thread.sleep(30); image.close(); image = scene.render(f * 30_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun listInDayAndNightAtBothFontSizes() {
        for (font in listOf(1f, 1.3f)) {
            val tag = if (font == 1f) "" else "-f13"
            val day = shoot("lista-licoes-dia$tag", false, font)
            val night = shoot("lista-licoes-noite$tag", true, font)
            assertTrue(day.isNotEmpty())
            assertFalse(day.contentEquals(night))
        }
    }
}
