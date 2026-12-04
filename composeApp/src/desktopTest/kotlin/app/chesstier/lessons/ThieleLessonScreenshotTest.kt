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
 * #583, andar 9 (AC-AUL-23, AC-TUT-12): prints da Thiele nas lições (abertura e dica, com as falas do catálogo dela) e no banner de apresentação.
 * A prova é o texto na tela: a fala do catálogo da Thiele aparece e nem a Sarah, nem o Raffi, nem a Lygia, nem o Vitor, nem a Laura.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ThieleLessonScreenshotTest {
    // Sem a fila de voz (a Thiele é só texto): o balão estático mostra a fala do catálogo dela.
    private val thieleLines = LessonLines.parse(File("src/commonMain/composeResources/files/coach/thiele/pt-BR.json").readText())
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun waitFor(timeoutMs: Long = 20_000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    @Test fun lessonOpeningAndHintCarryThieleLines() = runComposeUiTest {
        // Perfil real no andar 9 (sem Dev Mode): os tutores dos andares 1 a 7 vencidos, a lição 1 da Thiele aberta e ainda não feita.
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(floor = 9, firstSteps = true).apply(store) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.THIELE
        val stop = trail.lessons.first()
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides thieleLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "fareje o rastro até o fim"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura da Thiele (lição 1) deve aparecer no balão; na tela: " + onRoot().printToString().take(1500) }
        File(out, "thiele-licao-1-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        onNodeWithText("Dica").performClick()
        val hint = "Comece pelos xeques e pelas ameaças de mate"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(hint) }
        check(onAllNodesWithTextSafe(hint)) { "a dica da Thiele (lição 1) deve aparecer no balão" }
        File(out, "thiele-licao-1-dica.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi") && !onAllNodesWithTextSafe("Lygia") && !onAllNodesWithTextSafe("Vitor") && !onAllNodesWithTextSafe("Laura"), "nem a Sarah, nem o Raffi, nem a Lygia, nem o Vitor, nem a Laura aparecem no andar 9")
    }

    /** Outra lição do andar 9 (torre contra bispo ou cavalo): a abertura da Thiele na tela, também sem Sarah, Raffi, Lygia, Vitor nem Laura. */
    @Test fun otherFloor8LessonsOpenWithThieleLine() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        runBlocking {
            DebugSeed(floor = 9, firstSteps = true).apply(store)
            // As lições abrem em sequência: a 7 só abre com as 6 primeiras feitas.
            LocalProgressRepository(store).saveLessonProgress(TutorLessons.THIELE.tutorId, LessonProgress(completed = 6, firstSteps = true))
        }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        val trail = TutorLessons.THIELE
        val stop = trail.lessons.first { it.number == 7 }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { CompositionLocalProvider(LocalLessonLines provides thieleLines, LocalLessonTutor provides trail) { LessonPuzzleScreen(facade, trail, stop) {} } } } }
        val opening = "o final costuma empatar"
        waitFor { mainClock.advanceTimeBy(50); onAllNodesWithTextSafe(opening) }
        check(onAllNodesWithTextSafe(opening)) { "a abertura da Thiele (lição 7) deve aparecer no balão" }
        File(out, "thiele-licao-7-abertura.png").writeBytes(onRoot().captureToImage().toPng())
        assertTrue(!onAllNodesWithTextSafe("Sarah") && !onAllNodesWithTextSafe("Raffi") && !onAllNodesWithTextSafe("Lygia") && !onAllNodesWithTextSafe("Vitor") && !onAllNodesWithTextSafe("Laura"))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTextSafe(t: String) =
        onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun androidx.compose.ui.graphics.ImageBitmap.toPng(): ByteArray =
        Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes

    @Test fun presentationBannerIsThieles() {
        val thiele = checkNotNull(Roster.byId("thiele"))
        val scene = ImageComposeScene(1030, 2230, Density(2.5f)) {
            ChessTierTheme(night = false) { PaperBackground { IntroFrame(thiele, IntroTimeline(false).stateAt(4000), false, {}, startsLessons = true) } }
        }
        var image = scene.render(0)
        for (f in 1..30) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        File(out, "thiele-banner-apresentacao.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}
