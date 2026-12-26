package app.chesstier.lessons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.CoachCharacters
import app.chesstier.ui.LocalCoach
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.intro.IntroTimeline
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.LessonsContent
import app.chesstier.ui.momentCoach
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotEquals

/** #583, AC-AUL-23 / AC-VID-05: prints do andar 2 (banner de apresentação, lição, submapa) com o Raffi; saem em docs/design/583-raffi-retratos. */
class RaffiAndar2ScreenshotTest {
    private val out = File(System.getProperty("raffi.prints", "build/screenshots")).apply { mkdirs() }
    private val raffi = checkNotNull(Roster.byId("raffi"))

    private fun shoot(name: String, night: Boolean, content: @Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene(720, 1280, Density(2f)) {
            ChessTierTheme(night = night) { PaperBackground { CompositionLocalProvider(LocalCoach provides momentCoach(CoachCharacters.Sarah, raffi)) { content() } } }
        }
        try {
            var image = scene.render(0)
            for (f in 1..40) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close()
            File(out, "$name.png").writeBytes(bytes)
            return bytes
        } finally { scene.close() }
    }

    @Test fun banner() { for (n in listOf(false, true)) shoot("banner-raffi-${if (n) "noite" else "dia"}", n) { IntroFrame(raffi, IntroTimeline().stateAt(4000), false, {}) } }

    @Test fun submapa() { for (n in listOf(false, true)) shoot("submapa-raffi-${if (n) "noite" else "dia"}", n) { LessonsContent(TutorLessons.RAFFI, LessonProgress(completed = 0), onOpenStop = {}, onBack = {}) } }

    @Test fun licao() {
        val trail = TutorLessons.RAFFI
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize(); facade.completeFirstSteps(); facade.confirmDevMode() }
        check(runBlocking { facade.startTrailPuzzle(trail.lessons.first(), trail) })
        val day = shoot("licao-raffi-dia", false) { LessonPuzzleScreen(facade, trail, trail.lessons.first()) {} }
        val night = shoot("licao-raffi-noite", true) { LessonPuzzleScreen(facade, trail, trail.lessons.first()) {} }
        assertNotEquals(day.toList(), night.toList())
    }
}
