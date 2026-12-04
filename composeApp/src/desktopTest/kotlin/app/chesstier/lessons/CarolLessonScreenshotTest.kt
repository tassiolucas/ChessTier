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
 * #583, andar 3 (AC-AUL-23, AC-TUT-12): prints da Carol nas lições (abertura e dica, com as falas do catálogo dela) e no banner de apresentação.
 * A prova é o texto na tela: a fala do catálogo da Carol aparece e nem a Sarah nem o Raffi.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class CarolLessonScreenshotTest {
    // Sem a fila de voz (a Carol é só texto): o balão estático mostra a fala do catálogo dela.
    private val carolLines = LessonLines.parse(File("src/commonMain/composeResources/files/coach/carol/pt-BR.json").readText())
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun waitFor(timeoutMs: Long = 20_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    @Test fun lessonOpeningAndHintCarryCarolsLines() = runComposeUiTest {
        // Perfil real no andar 3 (sem Dev Mode): Sarah e Raffi vencidos, a lição 1 da Carol aberta e ainda não feita.
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(floor = 3, firstSteps = true).apply(store) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.CAROL
        val stop = trail.lessons.first()
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides carolLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "Ataque descoberto"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura da Carol (lição 1) deve aparecer no balão; na tela: " + onRoot().printToString().take(1500) }
        File(out, "carol-licao-1-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        onNodeWithText("Dica").performClick()
        val hint = "Olhe atrás da sua peça"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(hint) }
        check(onAllNodesWithTextSafe(hint)) { "a dica da Carol (lição 1) deve aparecer no balão" }
        File(out, "carol-licao-1-dica.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi"), "nem a Sarah nem o Raffi aparecem no andar 3")
    }

    /** As outras lições do andar 3 (mate sufocado e armadilhas da abertura): a abertura da Carol na tela, também sem Sarah nem Raffi. */
    @Test fun otherFloor3LessonsOpenWithCarolsLine() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        runBlocking {
            DebugSeed(floor = 3, firstSteps = true).apply(store)
            // As lições abrem em sequência: a 5 só abre com as 4 primeiras feitas.
            LocalProgressRepository(store).saveLessonProgress(TutorLessons.CAROL.tutorId, LessonProgress(completed = 4, firstSteps = true))
        }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.CAROL
        val stop = trail.lessons.first { it.number == 5 }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides carolLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "Mate sufocado"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura da Carol (lição 5) deve aparecer no balão" }
        File(out, "carol-licao-5-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi"))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTextSafe(t: String) =
        onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun androidx.compose.ui.graphics.ImageBitmap.toPng(): ByteArray =
        Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

    @Test fun presentationBannerIsCarols() {
        val carol = checkNotNull(Roster.byId("carol"))
        val scene = ImageComposeScene(1030, 2230, Density(2.5f)) {
            ChessTierTheme(night = false) { PaperBackground { IntroFrame(carol, IntroTimeline(false).stateAt(4000), false, {}, startsLessons = true) } }
        }
        var image = scene.render(0)
        for (f in 1..30) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        File(out, "carol-banner-apresentacao.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}
