package app.chesstier.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import app.chesstier.TrainingFacade
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.board.MockChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.data.InMemoryProgressRepository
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
 * #570: every screen with a board and every setup screen in landscape (640×360 and 800×360 dp), font 1× and 1.3×, day and night.
 * The test FAILS when a board is taller than the screen (or does not use its height) or when any text is cut: its layout
 * overflows (width, height or ellipsis), it crosses the screen edge, or a button covers it. The prints go to
 * `docs/design/570-paisagem/` for the review.
 */
@OptIn(ExperimentalTestApi::class)
class LandscapeScreenshotTest {
    private val out = File("../docs/design/570-paisagem").apply { mkdirs() }

    private class Screen(
        val name: String,
        val stack: BackStack,
        /** Screens with a board must report one that uses the height. */
        val board: Boolean,
        /** Lessons of Sarah already done, so the one under test is open without Dev Mode. */
        val lessonsDone: Int = 0,
        /** Buttons tapped, in order, after the screen opens (to reach a later stage). */
        val taps: List<String> = emptyList(),
        val setup: suspend (TrainingFacade) -> Unit = {},
    )

    private fun full(vararg screens: Destination.FullScreen) = BackStack(screens = screens.toList())

    private val screens = listOf(
        Screen("partida-livre", full(Destination.Match()), board = true) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        Screen("pegue-a-peca-sem-defesa", full(Destination.PlayLesson(3)), board = true, lessonsDone = 2) { f -> check(f.startTrailPuzzle(TutorLessons.SARAH.lessons[2], TutorLessons.SARAH)) },
        Screen("licao-1-torre-bispo-dama", full(Destination.PlayLesson(1)), board = true) { f -> check(f.startTrailPuzzle(TutorLessons.SARAH.lessons[0], TutorLessons.SARAH)) },
        Screen("primeiros-passos", full(Destination.FirstSteps), board = false),
        Screen("primeiros-passos-tabuleiro", full(Destination.FirstSteps), board = true, taps = listOf("Começar do zero")),
        Screen("tatica-diaria", full(Destination.AcademyTacticsPlay("daily")), board = true),
        Screen("tatica-tema", full(Destination.AcademyTacticsPlay("theme:fork")), board = true),
        Screen("final-aula", full(Destination.AcademyArea("endgames", "kqk")), board = true),
        Screen("meio-jogo-aula", full(Destination.AcademyArea("middlegame", MiddlegameCatalog.lessons.first().id)), board = true),
        Screen("aberturas-ficha", full(Destination.OpeningFicha("italiana")), board = true),
        Screen("aberturas-treino", full(Destination.OpeningTrain("italiana")), board = true),
        Screen("aberturas-lista", full(Destination.OpeningsList), board = false),
        Screen("tabuleiros-dos-tutores", full(Destination.TutorBoards), board = false),
        Screen("escolher-tabuleiro", full(Destination.BoardPicker), board = false),
        Screen("boas-vindas", full(Destination.Welcome), board = false),
        Screen("partida-livre-configurar", full(Destination.FreeSetup), board = false),
    )

    private fun facade(lessonsDone: Int = 0) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        progress = InMemoryProgressRepository().also { repo ->
            if (lessonsDone > 0) runBlocking { repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = lessonsDone, firstSteps = true)) }
        },
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps() } }

    private fun intersect(a: Rect, b: Rect) = a.intersect(b).let { if (it.width > 0f && it.height > 0f) it else null }

    private fun ancestors(node: SemanticsNode) = generateSequence(node.parent) { it.parent }

    /** Text that is cut in the current frame, as readable lines. */
    private fun cutTexts(nodes: List<SemanticsNode>, root: Rect): List<String> {
        val problems = mutableListOf<String>()
        val textNodes = nodes.filter { it.config.contains(SemanticsActions.GetTextLayoutResult) }
        val buttons = nodes.filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
        for (node in textNodes) {
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.firstOrNull() ?: continue
            val text = layout.layoutInput.text.text.take(40)
            // The part of the text a person can see: inside the screen and inside every scrolling parent.
            val scrolls = ancestors(node).filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }.toList()
            var visible: Rect? = intersect(node.boundsInRoot, root)
            for (s in scrolls) visible = visible?.let { intersect(it, s.boundsInRoot) }
            if (visible == null) continue // scrolled out: not on screen
            // didOverflow* fires on plain texts here, so the cut is measured: widest line vs its box, text height vs its box, "…".
            val widest = (0 until layout.lineCount).maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
            val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            if (widest > node.size.width + 1f || layout.size.height > node.size.height + 1f || ellipsized) {
                problems += "\"$text\": o texto não cabe na própria caixa (linha ${widest.toInt()} de ${node.size.width}px, altura ${layout.size.height} de ${node.size.height}px, reticências=$ellipsized)"
            }
            // A single word on more than one line was broken in the middle ("Bul/let").
            if (layout.lineCount > 1 && layout.layoutInput.text.text.none { it.isWhitespace() }) problems += "\"$text\": palavra quebrada no meio em ${layout.lineCount} linhas"
            val b = node.boundsInRoot
            if (b.left < root.left - 1f || b.right > root.right + 1f) problems += "\"$text\": passa da borda lateral da tela"
            if (scrolls.isEmpty() && (b.top < root.top - 1f || b.bottom > root.bottom + 1f)) problems += "\"$text\": passa da borda de cima ou de baixo da tela"
            for (button in buttons) {
                if (button.id == node.id || ancestors(node).any { it.id == button.id } || ancestors(button).any { it.id == node.id }) continue
                val covered = intersect(visible, button.boundsInRoot) ?: continue
                if (covered.width * covered.height > 4f) problems += "\"$text\": um botão cobre o texto"
            }
        }
        return problems.distinct()
    }

    private fun check(screen: Screen, wDp: Int, hDp: Int, fontScale: Float, night: Boolean): List<String> {
        val density = 1.5f
        val tag = "${screen.name}-${wDp}x$hDp-fonte${if (fontScale == 1f) "1x" else "1,3x"}-${if (night) "noite" else "dia"}"
        val facade = facade(screen.lessonsDone).also { runBlocking { screen.setup(it) } }
        val boards = mutableListOf<Rect>()
        val problems = mutableListOf<String>()
        runSkikoComposeUiTest(size = Size(wDp * density, hDp * density), density = Density(density, fontScale)) {
            // Screens animate forever (typing bubble, pulses): the clock is stepped by hand, never waited to idle.
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it }) {
                    ChessTierApp(facade, initialStack = screen.stack, introEnabled = false, skipWelcome = true, night = night)
                }
            }
            // Resources, puzzles and fichas load off the main thread: step frames until the board shows (at most ~20 s: the tactics bank is big).
            var step = 0
            while (step < 8 || (screen.board && boards.isEmpty() && step < 200)) { mainClock.advanceTimeBy(250); Thread.sleep(100); step++ }
            for (label in screen.taps) {
                onNodeWithText(label).performClick()
                repeat(10) { mainClock.advanceTimeBy(250); Thread.sleep(40) }
            }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val nodes = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            val board = boards.lastOrNull()
            if (screen.board) {
                if (board == null) problems += "nenhum tabuleiro na tela"
                else {
                    if (board.bottom > root.bottom + 1f || board.top < root.top - 1f) problems += "tabuleiro passa da altura: ${board.top}..${board.bottom} em ${root.height}"
                    if (board.right > root.right + 1f) problems += "tabuleiro passa da largura"
                    if (board.height < root.height * 0.75f) problems += "tabuleiro não usa a altura: ${board.height} de ${root.height}"
                }
            } else if (board != null && (board.bottom > root.bottom + 1f || board.top < root.top - 1f)) {
                problems += "tabuleiro passa da altura"
            }
            problems += cutTexts(nodes, root)
            val image = onRoot().captureToImage().asSkiaBitmap().let { Image.makeFromBitmap(it) }
            File(out, "$tag.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")).bytes)
        }
        return problems.map { "$tag: $it" }
    }

    @Test
    fun noBoardTallerThanTheScreenAndNoTextCut() {
        val failures = buildList {
            for (screen in screens) for (w in listOf(640, 800)) for (font in listOf(1f, 1.3f)) for (night in listOf(false, true)) {
                addAll(check(screen, w, 360, font, night))
            }
        }
        assertTrue(failures.isEmpty(), "paisagem com defeito (${failures.size}):\n" + failures.joinToString("\n"))
    }
}
