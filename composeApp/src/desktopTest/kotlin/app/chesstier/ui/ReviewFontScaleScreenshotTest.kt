package app.chesstier.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.DespachoNaThreadDoRender
import app.chesstier.MatchStack
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.qa.DebugSeed
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-REV-13 e AC-REV-14 (#831): a revisão da semente `lastGame=1` com a fonte em 1,3 (360x800 dp).
 * Prints em build/screenshots/revisao-*.png.
 */
@OptIn(ExperimentalTestApi::class)
class ReviewFontScaleScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun openedFacade(): TrainingFacade {
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(name = "Teste", coachId = "sarah", firstSteps = true, gamesPlayed = 4, lastGame = true).apply(store) }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = LocalProgressRepository(store), boardStore = store)
        runBlocking { facade.initialize() }
        assertTrue(facade.openReview(facade.recentGames.value.first()), "a revisão semeada abre")
        return facade
    }

    private fun shoot(facade: TrainingFacade, name: String, font: Float) {
        val despacho = DespachoNaThreadDoRender()
        val scene = ImageComposeScene(720, 1600, Density(2f, fontScale = font), coroutineContext = despacho) {
            ChessTierApp(facade, initialStack = MatchStack, introEnabled = false, skipWelcome = true)
        }
        try {
            var image = scene.render(0)
            for (frame in 1..40) {
                Thread.sleep(50); despacho.drenar()
                val next = scene.render(frame * 50_000_000L); image.close(); image = next
            }
            File(out, "$name.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")).bytes)
            image.close()
        } finally {
            scene.close()
        }
    }

    private fun androidx.compose.ui.test.SkikoComposeUiTest.count(text: String) =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

    private fun androidx.compose.ui.test.SkikoComposeUiTest.settle() {
        repeat(40) { Thread.sleep(50); mainClock.advanceTimeBy(50) }
    }

    @Test
    fun `AC-REV-13 durante a revisao o balao nao diz Sua vez`() {
        shoot(openedFacade(), "revisao-fonte13", 1.3f) // o print primeiro: sair da tela fecha a revisão
        val facade = openedFacade()
        runSkikoComposeUiTest {
            mainClock.autoAdvance = false // a partida tem animação sem fim: waitForIdle nunca volta
            setContent { ChessTierApp(facade, initialStack = MatchStack, introEnabled = false, skipWelcome = true) }
            settle()
            assertEquals(1, count("Lance-chave 1 de 1"), "a revisão está na tela")
            assertEquals(0, count("Sua vez"), "o balão da revisão não pode dizer 'Sua vez.'")
        }
    }

    @Test
    fun `AC-REV-14 trocar a fonte recria a tela e a revisao continua aberta`() {
        val facade = openedFacade()
        runSkikoComposeUiTest(androidx.compose.ui.geometry.Size(720f, 1600f), Density(2f)) {
            mainClock.autoAdvance = false
            // A Activity recriada: o saved state é salvo, a composição inteira sai (os DisposableEffect rodam) e volta com o estado restaurado.
            var registry by androidx.compose.runtime.mutableStateOf(androidx.compose.runtime.saveable.SaveableStateRegistry(null) { true })
            var font by androidx.compose.runtime.mutableStateOf(1.0f)
            var alive by androidx.compose.runtime.mutableStateOf(true)
            setContent {
                val base = LocalDensity.current
                if (alive) { // a chave do saved state tem de ser a mesma antes e depois: a tela sai e volta no mesmo lugar da composição
                    CompositionLocalProvider(
                        androidx.compose.runtime.saveable.LocalSaveableStateRegistry provides registry,
                        LocalDensity provides Density(base.density, font),
                    ) { ChessTierApp(facade, initialStack = MatchStack, introEnabled = false, skipWelcome = true) }
                }
            }
            settle()
            assertEquals(1, count("Lance-chave 1 de 1"), "a revisão abriu")
            val saved = registry.performSave()
            alive = false // a Activity é destruída: a composição inteira sai e os DisposableEffect rodam
            mainClock.advanceTimeBy(100)
            font = 1.3f
            registry = androidx.compose.runtime.saveable.SaveableStateRegistry(saved) { true }
            alive = true
            settle()
            assertEquals(1, count("Lance-chave 1 de 1"), "a revisão fechou ao trocar a fonte")
            val image = onRoot().captureToImage()
            val png = org.jetbrains.skia.Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(out, "revisao-fonte13-depois-da-troca.png").writeBytes(png)
        }
    }
}
