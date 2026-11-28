package app.chesstier.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.PlayerColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * Gate v1 (27/11): the layout rules measured with the EMULATOR's screen, 1080×2400 px at 420 dpi (2,625 px/dp), that is 411×914 dp
 * in portrait and 914×411 dp in landscape; the desktop prints use 360×640 / 640×360 at 2×, where the bugs did not show.
 * Prints go to `build/screenshots/gate-emulador/`.
 *
 * AC-LAY-11: Sarah's bust is at least 128 dp tall on every screen where she speaks.
 * AC-JOG-03 / AC-LAY-01: in landscape at font 1,3 the free-match clock buttons are whole (not cut at the foot).
 * AC-JOG-03: in portrait at font 1,3 a clock label stays on one line (no "Bulle t", "Rápi do", "Clás sico").
 */
@OptIn(ExperimentalTestApi::class)
class GateEmulatorLayoutScreenshotTest {
    private val out = File("build/screenshots/gate-emulador").apply { mkdirs() }
    private val dpr = 2.625f
    private val portrait = 411 to 914
    private val landscape = 914 to 411
    private val labels = listOf("Bullet", "Blitz", "Rápido", "Clássico")

    /** The clickable button with this label (the board name "Clássico" has the same text, without a click). */
    private fun androidx.compose.ui.test.SkikoComposeUiTest.button(label: String): SemanticsNode =
        onAllNodesWithText(label).fetchSemanticsNodes().first { it.config.contains(SemanticsActions.OnClick) }

    private fun SemanticsNode.unclipped() = Rect(positionInRoot, Size(size.width.toFloat(), size.height.toFloat()))

    private fun png(name: String, image: org.jetbrains.skia.Bitmap) {
        File(out, "$name.png").writeBytes((Image.makeFromBitmap(image).encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
    }

    // ---- AC-LAY-11 ----
    private class Screen(val name: String, val stack: BackStack, val lessonsDone: Int = 0, val setup: suspend (TrainingFacade) -> Unit = {})

    private val sarahScreens = listOf(
        Screen("partida", BackStack(screens = listOf(Destination.Match()))) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        Screen("licao", BackStack(screens = listOf(Destination.PlayLesson(3))), lessonsDone = 2) { check(it.startTrailPuzzle(TutorLessons.SARAH.lessons[2], TutorLessons.SARAH)) },
        Screen("treino", BackStack(screens = listOf(Destination.Training("sarah")))),
        Screen("revisao-de-erros", BackStack(screens = listOf(Destination.LessonReview))) { it.reportMistake(app.chesstier.mistakes.MistakeOrigin.GAME, "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7", "Sarah", "Erro grave na partida") },
        Screen("primeiros-passos", BackStack(screens = listOf(Destination.FirstSteps))),
    )

    private fun facade(lessonsDone: Int) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        progress = InMemoryProgressRepository().also { repo ->
            if (lessonsDone > 0) runBlocking { repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = lessonsDone, firstSteps = true)) }
        },
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps() } }

    /** Height in dp of every "sarah-bust" on screen after the screen settles. */
    private fun bustHeights(screen: Screen, size: Pair<Int, Int>, fontScale: Float): List<Float> {
        val facade = facade(screen.lessonsDone).also { runBlocking { screen.setup(it) } }
        var heights = emptyList<Float>()
        runSkikoComposeUiTest(size = Size(size.first * dpr, size.second * dpr), density = Density(dpr, fontScale)) {
            mainClock.autoAdvance = false
            setContent { ChessTierApp(facade, initialStack = screen.stack, introEnabled = false, skipWelcome = true, night = false) }
            repeat(10) { mainClock.advanceTimeBy(250); Thread.sleep(100) }
            heights = onAllNodesWithTag("sarah-bust").fetchSemanticsNodes().map { it.size.height / dpr }
            png("sarah-${screen.name}-${size.first}x${size.second}-fonte$fontScale", onRoot().captureToImage().asSkiaBitmap())
        }
        return heights
    }

    /** The match with a long coach line (and optionally the teaching-choice bar): the Sarah area is at its tightest. */
    private fun longBubbleBustHeights(size: Pair<Int, Int>, fontScale: Float, withChoice: Boolean): List<Float> {
        var heights = emptyList<Float>()
        runSkikoComposeUiTest(size = Size(size.first * dpr, size.second * dpr), density = Density(dpr, fontScale)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground {
                        val moves = listOf("e4", "e5", "Qh5", "Nc6", "Qxf7")
                        app.chesstier.ui.match.MatchContent(
                            app.chesstier.match.MatchUiState.of(2, "Sarah", PlayerColor.WHITE, true, "r1bqkbnr/pppp1Qpp/2n5/4p3/4P3/8/PPPP1PPP/RNB1KBNR b KQkq - 0 3", 582_000, 541_000, moves),
                            listOf("Essa dama saiu cedo demais e o peão de f7 estava protegido pelo rei. Antes de capturar, pergunte: quem defende a casa? Quer voltar o lance e procurar outro plano, ou seguir jogando para ver a resposta?"),
                            app.chesstier.match.HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
                            inPlaceOfMoveBar = if (withChoice) ({ app.chesstier.ui.kit.DsButton("Seguir jogando", {}, Modifier.fillMaxWidth(), primary = true) }) else null,
                        ) { ChessBoardView(app.chesstier.chess.ChessGame.STARTING_PLACEMENT, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth()) }
                    }
                }
            }
            repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(60) }
            heights = onAllNodesWithTag("sarah-bust").fetchSemanticsNodes().map { it.size.height / dpr }
            png("sarah-balao-longo${if (withChoice) "-ensino" else ""}-${size.first}x${size.second}-fonte$fontScale", onRoot().captureToImage().asSkiaBitmap())
        }
        return heights
    }

    @Test
    fun `AC-LAY-11 Sarah is at least 128 dp tall on the emulator screen`() {
        val problems = buildList {
            for (screen in sarahScreens) for (size in listOf(portrait, landscape)) for (font in listOf(1f, 1.3f)) {
                val heights = bustHeights(screen, size, font)
                if (heights.isEmpty()) add("${screen.name} ${size.first}x${size.second} font $font: no bust on screen")
                heights.filter { it < 127.5f }.forEach { add("${screen.name} ${size.first}x${size.second} font $font: bust only $it dp tall") }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `AC-LAY-11 Sarah stays 128 dp tall with a long line and the teaching panel`() {
        val problems = buildList {
            for (size in listOf(portrait, landscape)) for (font in listOf(1f, 1.3f)) for (choice in listOf(false, true)) {
                val heights = longBubbleBustHeights(size, font, choice)
                if (heights.isEmpty()) add("${size.first}x${size.second} font $font choice=$choice: no bust")
                heights.filter { it < 127.5f }.forEach { add("${size.first}x${size.second} font $font choice=$choice: bust only $it dp tall") }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    // ---- AC-JOG-03 / AC-LAY-01 ----
    private fun runFreeSetup(size: Pair<Int, Int>, fontScale: Float, name: String, check: androidx.compose.ui.test.SkikoComposeUiTest.() -> List<String>): List<String> {
        var problems = emptyList<String>()
        runSkikoComposeUiTest(size = Size(size.first * dpr, size.second * dpr), density = Density(dpr, fontScale)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground {
                        // The Rápido rhythms are open, as the Dono saw the screen, so every clock button is on screen.
                        FreeSetupContent(EngineKind.HUMAN_MAIA, 1100, FreeMatchColor.WHITE, FreeClockCategory.RAPID, FreeClockCategory.RAPID.rhythms[0], CommonBoardSet.CLASSICO, {}, {}, {}, {}, {}, {}, {}, {})
                    }
                }
            }
            repeat(6) { mainClock.advanceTimeBy(250); Thread.sleep(50) }
            problems = check()
            png("jogo-livre-$name-${size.first}x${size.second}-fonte$fontScale", onRoot().captureToImage().asSkiaBitmap())
        }
        return problems.map { "${size.first}x${size.second} font $fontScale: $it" }
    }

    /** Drags the panel up to its end, advancing the clock by hand (performScrollTo waits for an idle that never comes with autoAdvance off). */
    private fun androidx.compose.ui.test.SkikoComposeUiTest.scrollToEnd(x: Float) {
        repeat(6) {
            onRoot().performTouchInput { swipe(start = Offset(width * x, height * 0.8f), end = Offset(width * x, height * 0.1f)) }
            repeat(4) { mainClock.advanceTimeBy(250); Thread.sleep(30) }
        }
    }

    @Test
    fun `AC-JOG-03 AC-LAY-01 landscape font 1,3 clock buttons are whole at the foot of the panel`() {
        val problems = runFreeSetup(landscape, 1.3f, "paisagem") {
            scrollToEnd(0.75f) // the game column is the right half
            buildList {
                for (label in labels) {
                    val node = button(label)
                    val button = node.unclipped()
                    // The scroll viewport that holds it: the nearest ancestor with a vertical scroll range.
                    val viewport = generateSequence(node.parent) { it.parent }.firstOrNull { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }?.boundsInRoot
                    if (viewport == null) add("\"$label\": not inside a scroll")
                    else if (button.bottom > viewport.bottom + 1f || button.top < viewport.top - 1f) add("\"$label\" cut: button ${button.top}..${button.bottom} px, viewport ${viewport.top}..${viewport.bottom} px")
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun `AC-JOG-03 portrait font 1,3 clock labels stay on one line`() {
        for (font in listOf(1f, 1.3f)) {
            val problems = runFreeSetup(portrait, font, "retrato") {
                buildList {
                    for (label in labels) {
                        val node = button(label)
                        val results = mutableListOf<TextLayoutResult>()
                        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
                        val layout = results.firstOrNull()
                        if (layout == null) add("\"$label\": no text layout")
                        else if (layout.lineCount != 1) add("\"$label\" breaks into ${layout.lineCount} lines")
                    }
                }
            }
            assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        }
    }
}
