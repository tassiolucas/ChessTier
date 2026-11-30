package app.chesstier.lessons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.EloChange
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonCompleteScreen
import app.chesstier.ui.lessons.LessonsContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #531: the lesson end screen and the list that follows it, with the unlocked lesson highlighted and in view, day and night. */
class LessonCompleteScreenshotTest {
    private val out = File("build/screenshots/lesson-complete").apply { mkdirs() }

    private fun shoot(name: String, content: @Composable () -> Unit) = listOf(false, true).forEach { night ->
        val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { content() } }
            }
        }
        // Let the scroll-to-next effect run before the capture.
        repeat(30) { scene.render(it * 16_000_000L) }
        val image = scene.render(1_000_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    @Test fun complete() = shoot("conclusao") {
        LessonCompleteScreen("Lição 2", EloChange(612, 622, false), "Lição 3 liberada", onContinue = {})
    }

    @Test fun listShowsTheNextOneInView() = shoot("lista-proxima") {
        LessonsContent(TutorLessons.SARAH, LessonProgress(completed = 2), onOpenStop = {}, onBack = {})
    }
}
