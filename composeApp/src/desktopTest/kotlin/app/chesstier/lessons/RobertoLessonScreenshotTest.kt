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
 * #583, andar 4 (AC-AUL-23, AC-TUT-12): prints do Roberto nas lições (abertura e dica, com as falas do catálogo dele) e no banner de apresentação.
 * A prova é o texto na tela: a fala do catálogo do Roberto aparece e nem a Sarah, nem o Raffi, nem a Carol.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class RobertoLessonScreenshotTest {
    // Sem a fila de voz (o Roberto é só texto): o balão estático mostra a fala do catálogo dele.
    private val robertoLines = LessonLines.parse(File("src/commonMain/composeResources/files/coach/roberto/pt-BR.json").readText())
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun waitFor(timeoutMs: Long = 20_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    @Test fun lessonOpeningAndHintCarryRobertosLines() = runComposeUiTest {
        // Perfil real no andar 4 (sem Dev Mode): Sarah, Raffi e Carol vencidos, a lição 1 do Roberto aberta e ainda não feita.
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(floor = 4, firstSteps = true).apply(store) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.ROBERTO
        val stop = trail.lessons.first()
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides robertoLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "Desvio: um golpe"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura do Roberto (lição 1) deve aparecer no balão; na tela: " + onRoot().printToString().take(1500) }
        File(out, "roberto-licao-1-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        onNodeWithText("Dica").performClick()
        val hint = "Quem protege a peça que você quer"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(hint) }
        check(onAllNodesWithTextSafe(hint)) { "a dica do Roberto (lição 1) deve aparecer no balão" }
        File(out, "roberto-licao-1-dica.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi") && !onAllNodesWithTextSafe("Carol"), "nem a Sarah, nem o Raffi, nem a Carol aparecem no andar 4")
    }

    /** As outras lições do andar 4 (oposição): a abertura do Roberto na tela, também sem Sarah, Raffi nem Carol. */
    @Test fun otherFloor4LessonsOpenWithRobertosLine() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        runBlocking {
            DebugSeed(floor = 4, firstSteps = true).apply(store)
            // As lições abrem em sequência: a 5 só abre com as 4 primeiras feitas.
            LocalProgressRepository(store).saveLessonProgress(TutorLessons.ROBERTO.tutorId, LessonProgress(completed = 4, firstSteps = true))
        }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.ROBERTO
        val stop = trail.lessons.first { it.number == 5 }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides robertoLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "Oposição: os dois reis"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura do Roberto (lição 5) deve aparecer no balão" }
        File(out, "roberto-licao-5-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi") && !onAllNodesWithTextSafe("Carol"))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTextSafe(t: String) =
        onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun androidx.compose.ui.graphics.ImageBitmap.toPng(): ByteArray =
        Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

    @Test fun presentationBannerIsRobertos() {
        val roberto = checkNotNull(Roster.byId("roberto"))
        val scene = ImageComposeScene(1030, 2230, Density(2.5f)) {
            ChessTierTheme(night = false) { PaperBackground { IntroFrame(roberto, IntroTimeline(false).stateAt(4000), false, {}, startsLessons = true) } }
        }
        var image = scene.render(0)
        for (f in 1..30) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        File(out, "roberto-banner-apresentacao.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}
