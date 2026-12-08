package app.chesstier.lessons

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.qa.DebugSeed
import app.chesstier.lessons.LessonLines
import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.intro.IntroTimeline
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.LocalLessonLines
import app.chesstier.ui.lessons.LocalLessonTutor
import app.chesstier.ui.CoachCharacters
import app.chesstier.ui.LocalCoach
import app.chesstier.ui.momentCoach
import androidx.compose.runtime.CompositionLocalProvider
import app.chesstier.ui.readLessonPack
import androidx.compose.ui.graphics.asSkiaBitmap
import java.io.File
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * #900, AC-TUT-13: prints desktop das falas novas do Raffi (banner de apresentação, abertura e dica da lição 1, abertura da lição 5).
 * A prova é o texto novo na tela. Saem em build/screenshots (propriedade `raffi900.prints` muda a pasta; versionados em docs/design/900-raffi-tom).
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class RaffiTomScreenshotTest {
    private val raffiLines = LessonLines.parse(File("src/commonMain/composeResources/files/coach/raffi/pt-BR.json").readText())
    private val out = File(System.getProperty("raffi900.prints", "build/screenshots")).apply { mkdirs() }

    private fun waitFor(timeoutMs: Long = 20_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.has(t: String) = onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun androidx.compose.ui.graphics.ImageBitmap.toPng(): ByteArray =
        Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

    private fun openLesson(completed: Int, number: Int, block: (androidx.compose.ui.test.ComposeUiTest) -> Unit) = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        runBlocking {
            DebugSeed(floor = 2, firstSteps = true).apply(store)
            LocalProgressRepository(store).saveLessonProgress(TutorLessons.RAFFI.tutorId, LessonProgress(completed = completed, firstSteps = true))
        }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.RAFFI
        val stop = trail.lessons.first { it.number == number }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides raffiLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        block(this)
    }

    @Test fun `AC-TUT-13 licao 1 mostra a abertura e a dica novas do Raffi`() = openLesson(0, 1) { t ->
        val opening = "Garfo do cavalo! Um salto"
        waitFor { t.mainClock.advanceTimeBy(50); t.has(opening) }
        check(t.has(opening)) { "a abertura nova do Raffi (lição 1) deve aparecer no balão" }
        File(out, "raffi-licao-1-abertura.png").writeBytes(t.onRoot().captureToImage().toPng())
        t.onNodeWithText("Dica").performClick()
        val hint = "Dica na mão!"
        waitFor { t.mainClock.advanceTimeBy(50); t.has(hint) }
        check(t.has(hint)) { "a dica nova do Raffi (lição 1) deve aparecer no balão" }
        File(out, "raffi-licao-1-dica.png").writeBytes(t.onRoot().captureToImage().toPng())
        assertTrue(!t.has("Sarah") && !t.has("gato"))
    }

    @Test fun `AC-TUT-13 licao 5 mostra a abertura nova do Raffi`() = openLesson(4, 5) { t ->
        val opening = "Mate em dois: primeiro o lance que prepara"
        waitFor { t.mainClock.advanceTimeBy(50); t.has(opening) }
        check(t.has(opening)) { "a abertura nova do Raffi (lição 5) deve aparecer no balão" }
        File(out, "raffi-licao-5-abertura.png").writeBytes(t.onRoot().captureToImage().toPng())
    }

    @Test fun `AC-TUT-13 banner de apresentacao com a fala nova`() {
        val raffi = checkNotNull(Roster.byId("raffi"))
        val scene = ImageComposeScene(720, 1280, Density(2f)) {
            ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalCoach provides momentCoach(CoachCharacters.Lia, raffi)) { IntroFrame(raffi, IntroTimeline(false).stateAt(4000), false, {}, startsLessons = true) } } }
        }
        try {
            var image = scene.render(0)
            for (f in 1..40) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
            File(out, "raffi-banner-apresentacao.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        } finally { scene.close() }
    }
}
