package app.chesstier.badge

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.intro.IntroTimeline
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.badge.CollectiblesScreen
import app.chesstier.ui.intro.IntroFrame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Boards 5h (exam presentation) and Colecionáveis with the Sarah insignia, day and night. */
class ExamScreensScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val docs = File("../docs/design/exam-day").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean, content: @Composable () -> Unit) {
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        var image = scene.render(0)
        for (f in 1..30) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name.png").writeBytes(bytes)
        File(docs, "$name.png").writeBytes(bytes)
    }

    @Test fun examIntroAndCollectiblesInDayAndNight() {
        val sarah = checkNotNull(Roster.byId("sarah"))
        val resolved = checkNotNull(resolveExam(JourneyProgress(), app.chesstier.lessons.LessonsProgress().with("sarah", app.chesstier.lessons.LessonProgress(completed = 15)), 1, 1.0, 800))
        val won = resolved.journey
        val badge = checkNotNull(resolved.badge)
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            shoot("exam-intro-$tag", night) { IntroFrame(sarah, IntroTimeline().stateAt(4000), false, {}) }
            shoot("badge-earned-$tag", night) { app.chesstier.ui.badge.BadgeEarnedScreen(badge, onContinue = {}) }
            shoot("collectibles-$tag", night) { CollectiblesScreen(won) }
        }
    }
}
