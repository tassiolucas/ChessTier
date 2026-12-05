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
 * #583, andar 11 (AC-AUL-23, AC-TUT-12): prints do Raphael nas lições (abertura e dica, com as falas do catálogo dele) e no banner de apresentação.
 * A prova é o texto na tela: a fala do catálogo do Raphael aparece e nem a Sarah, nem o Raffi, nem o Igor nem o Fabiano.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class RaphaelLessonScreenshotTest {
    // Sem a fila de voz (o Raphael é só texto): o balão estático mostra a fala do catálogo dele.
    private val raphaelLines = LessonLines.parse(File("src/commonMain/composeResources/files/coach/raphael/pt-BR.json").readText())
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun waitFor(timeoutMs: Long = 20_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    @Test fun lessonOpeningAndHintCarryRaphaelsLines() = runComposeUiTest {
        // Perfil real no andar 11 (sem Dev Mode): Sarah até o Igor vencidos, a lição 1 do Raphael aberta e ainda não feita.
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(floor = 11, firstSteps = true).apply(store) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.RAPHAEL
        val stop = trail.lessons.first()
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides raphaelLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "Puzzle de Super GM"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura do Raphael (lição 1) deve aparecer no balão; na tela: " + onRoot().printToString().take(1500) }
        File(out, "raphael-licao-1-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        onNodeWithText("Dica").performClick()
        val hint = "Comece pelos lances forçados"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(hint) }
        check(onAllNodesWithTextSafe(hint)) { "a dica do Raphael (lição 1) deve aparecer no balão" }
        File(out, "raphael-licao-1-dica.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi") && !onAllNodesWithTextSafe("Igor") && !onAllNodesWithTextSafe("Fabiano"), "nem a Sarah, nem o Raffi, nem o Igor nem o Fabiano aparecem no andar 11")
    }

    /** As outras lições do andar 11 (defesa de elite): a abertura do Raphael na tela, também sem Sarah, Raffi, Igor nem Fabiano. */
    @Test fun otherFloor11LessonsOpenWithRaphaelsLine() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        runBlocking {
            DebugSeed(floor = 11, firstSteps = true).apply(store)
            // As lições abrem em sequência: a 7 só abre com as 6 primeiras feitas.
            LocalProgressRepository(store).saveLessonProgress(TutorLessons.RAPHAEL.tutorId, LessonProgress(completed = 6, firstSteps = true))
        }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.RAPHAEL
        val stop = trail.lessons.first { it.number == 7 }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides raphaelLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "Posição de elite, e você defende"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura do Raphael (lição 7) deve aparecer no balão" }
        File(out, "raphael-licao-7-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi") && !onAllNodesWithTextSafe("Igor") && !onAllNodesWithTextSafe("Fabiano"))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTextSafe(t: String) =
        onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun androidx.compose.ui.graphics.ImageBitmap.toPng(): ByteArray =
        Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

    @Test fun presentationBannerIsRaphaels() {
        val raphael = checkNotNull(Roster.byId("raphael"))
        val scene = ImageComposeScene(1030, 2230, Density(2.5f)) {
            ChessTierTheme(night = false) { PaperBackground { IntroFrame(raphael, IntroTimeline(false).stateAt(4000), false, {}, startsLessons = true) } }
        }
        var image = scene.render(0)
        for (f in 1..30) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        File(out, "raphael-banner-apresentacao.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}
