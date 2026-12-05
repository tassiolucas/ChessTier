package app.chesstier.lessons

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.ui.lessons.LessonsContent
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** #583, AC-AUL-39: prints do placeholder dos andares 3 (Carol) e 12 (Fabiano): banner e submapa (a tela de lição com cabeçalho de morador saiu no #398; a partida da lição usa o Portrait da PlayScreen) em retrato, paisagem e fonte 1,3. */
class PlaceholderAndar3e12ScreenshotTest {
    private val out = File(System.getProperty("placeholder.prints", "build/screenshots/placeholder")).apply { mkdirs() }

    private fun shoot(name: String, w: Int, h: Int, font: Float, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(w * 2, h * 2, Density(2f, font)) { ChessTierTheme(night = false) { PaperBackground { content() } } }
        try {
            var image = scene.render(0)
            for (f in 1..40) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close()
            assertTrue(bytes.size > 1000)
            File(out, "$name.png").writeBytes(bytes)
        } finally { scene.close() }
    }

    @Test fun prints() {
        val shapes = listOf(Triple("retrato", 360 to 800, 1f), Triple("paisagem", 800 to 360, 1f), Triple("fonte13", 360 to 800, 1.3f))
        for (id in listOf("carol", "fabiano")) {
            val o = checkNotNull(Roster.byId(id))
            val trail = TutorLessons.all.first { it.tutorId == id }
            for ((tag, size, font) in shapes) {
                val (w, h) = size
                shoot("banner-$id-$tag", w, h, font) { IntroFrame(o, IntroTimeline().stateAt(4000), false, {}) }
                shoot("submapa-$id-$tag", w, h, font) { LessonsContent(trail, LessonProgress(completed = 0), onOpenStop = {}, onBack = {}) }
            }
        }
    }
}
