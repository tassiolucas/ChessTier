package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.runtime.CompositionLocalProvider
import app.chesstier.mistakes.MistakeOrigin
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.Composable
import app.chesstier.academy.notation.NotationCourse
import app.chesstier.academy.notation.NotationCourseScreen
import app.chesstier.academy.notation.NotationExerciseScreen
import app.chesstier.academy.notation.NotationProgressStore
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.StarRun
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import app.chesstier.ui.lessons.LessonMatchScreen
import app.chesstier.ui.lessons.LessonMatchUi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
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

private const val BUBBLE_START = "Essa dama saiu cedo"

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
        /** Screens that need no navigation (stateless ones) are composed directly, inside the theme and the full-screen frame. */
        /** A sheet over the screen (scrim, buttons) on purpose: the check "a button covers the text" does not apply. */
        val modal: Boolean = false,
        val direct: (@Composable () -> Unit)? = null,
        /** #648: a bar fixed at the foot (the teaching choice) carries this tag; it must not overlap the board. */
        val choiceTag: String? = null,
    /** #649: the start of the coach bubble; it must be on screen, whole, in the semantics tree (not only the tail arrow). */
    val bubbleStart: String? = null,
        /** #660: the panel is scrolled to the end and this button must then be whole on screen (not under the edge). */
        val lastButton: String? = null,
        /** Where (fraction of the width) the scroll swipe lands: 0.75 reaches the right panel of a two-column screen. */
        val scrollAtX: Float = 0.5f,
        /** #667: buttons that must be whole on screen WITHOUT scrolling (a row under the panel edge reads as cut). */
        val wholeButtons: List<String> = emptyList(),
        /** #670: (text, fraction of the width) pairs: the panel at that x is scrolled to the end and the text must then be whole inside every scroll area and the screen. */
        val endTexts: List<Pair<String, Float>> = emptyList(),
        val setup: suspend (TrainingFacade) -> Unit = {},
    )

    private fun full(vararg screens: Destination.FullScreen) = BackStack(screens = screens.toList())

    private val screens = listOf(
        Screen("partida-livre", full(Destination.Match()), board = true) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        // #632: the coach explaining a teaching moment is a long bubble; in landscape at 1.3x it must show whole (the panel scrolls).
        Screen("partida-balao-longo", full(Destination.Match()), board = true, direct = { LongBubbleMatch(withChoice = false) }),
        // #648: the same match with the teaching-moment panel open: the three buttons must not cover the board.
        Screen("partida-ensino-painel", full(Destination.Match()), board = true, choiceTag = "teaching-choice", bubbleStart = BUBBLE_START, direct = { LongBubbleMatch(withChoice = true) }),

        // #660: the post-game review with the "Brancas / Pretas" new-game buttons under it: the last button must not be cut at the foot.
        Screen("partida-revisao-fim", full(Destination.Match()), board = true, lastButton = "Pretas", direct = { ReviewEndMatch() }),

        Screen("pegue-a-peca-sem-defesa", full(Destination.PlayLesson(3)), board = true, lessonsDone = 2) { f -> check(f.startTrailPuzzle(TutorLessons.SARAH.lessons[2], TutorLessons.SARAH)) },
        Screen("licao-1-torre-bispo-dama", full(Destination.PlayLesson(1)), board = true) { f -> check(f.startTrailPuzzle(TutorLessons.SARAH.lessons[0], TutorLessons.SARAH)) },
        Screen("primeiros-passos", full(Destination.FirstSteps), board = false),
        Screen("primeiros-passos-tabuleiro", full(Destination.FirstSteps), board = true, taps = listOf("Começar do zero"), endTexts = listOf("cada casa" to 0.75f)),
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
        Screen("partida-livre-configurar", full(Destination.FreeSetup), board = false, lastButton = "Rápido", scrollAtX = 0.75f, endTexts = listOf("Elo 1" to 0.25f)),
        // #570, QA round 2: screens whose code changed and had no print or test.
        Screen("licao-exercicio", full(Destination.Lesson("sarah", "sarah_1")), board = true),
        Screen("licao-partida", full(Destination.Match()), board = true, direct = { LessonMatchScreen(lessonMatchUi, false, {}, {}, {}, {}, {}, {}) }),
        Screen("licao-partida-opcoes", full(Destination.Match()), board = true, modal = true, direct = { LessonMatchScreen(lessonMatchUi, true, {}, {}, {}, {}, {}, {}) }),
        Screen("notacao-lista", full(Destination.Match()), board = false, direct = { FullScreenFrame({}) { NotationCourseScreen(NotationProgressStore(InMemoryKeyValueStore()), onOpen = {}) } }),
    ) + listOf("mv-knight", "pick-knight", "gm-reply", "gm-seq-open").map { id ->
        Screen("notacao-$id", full(Destination.Match()), board = id != "gm-reply", // gm-reply is answered from a list: no board
             direct = { FullScreenFrame({}) { NotationExerciseScreen(NotationCourse.exercises.first { it.id == id }, onSolved = {}) } })
    } + listOf(
        FirstStepsStage.BOARD to true, FirstStepsStage.START_POSITION to true, FirstStepsStage.PIECE to true, FirstStepsStage.CHALLENGE to true,
        FirstStepsStage.VALUES to false, FirstStepsStage.CAPTURE to true, FirstStepsStage.FINISH to false, FirstStepsStage.TEST to true,
    ).map { (stage, board) ->
        Screen("primeiros-passos-${stage.name.lowercase().replace('_', '-')}", full(Destination.Match()), board = board, endTexts = if (stage == FirstStepsStage.BOARD) listOf("cada casa" to 0.75f) else emptyList(), direct = {
            FirstStepsContent(FirstStepsFlow(stage = stage, run = when (stage) { FirstStepsStage.PIECE -> StarRun.demo(FirstPiece.entries[0]); FirstStepsStage.CHALLENGE -> StarRun.challenge(FirstPiece.entries[0]); else -> null }), {}, {}, {})
        })
    } + listOf(
        // #570, achados das qaboxes: o Treino livre (revisão dos erros), a partida da aba Jogo livre e a barra inferior com fonte 1,3x.
        Screen("treino-livre", full(Destination.LessonReview), board = true) { it.reportMistake(MistakeOrigin.GAME, SCHOLAR_MATE_IN_ONE, "h5f7", "Sarah", "Erro grave na partida") },
        Screen("jogo-livre-aba", BackStack(tab = Destination.FreePlay), board = true) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        Screen("aba-inicio", BackStack(tab = Destination.Home), board = false),
        Screen("aba-jogo-livre", BackStack(tab = Destination.FreePlay), board = false, endTexts = listOf("Elo 1" to 0.25f, "Clássico" to 0.75f)),
        // #670: preparação do Jogo livre; Elo e Bullet/Blitz/Rápido/Clássico têm de aparecer inteiros ao rolar o painel até o fim.
        Screen("partida-livre-configurar-ritmo", full(Destination.FreeSetup), board = false, endTexts = listOf("Elo 1" to 0.25f, "Blitz" to 0.75f, "Clássico" to 0.75f)),
        Screen("aba-licoes", BackStack(tab = Destination.LessonsMap), board = false),
        Screen("aba-academia", BackStack(tab = Destination.Academy), board = false, taps = listOf("Entendi")),
        Screen("aba-colecionaveis", BackStack(tab = Destination.Collectibles), board = false),
        Screen("aberturas-treino-cartas", full(Destination.OpeningTrain("italiana")), board = true, taps = listOf("Começar")),
        Screen("final-treino", full(Destination.AcademyArea("endgames", "kqk")), board = true, taps = listOf("Treinar o final")),
        Screen("meio-jogo-treino", full(Destination.AcademyArea("middlegame", MiddlegameCatalog.lessons.first().id)), board = true, taps = listOf("Treinar posições")),
    )

    @Composable
    private fun LongBubbleMatch(withChoice: Boolean) {
            val moves = listOf("e4", "e5", "Qh5", "Nc6", "Qxf7")
            app.chesstier.ui.match.MatchContent(
                app.chesstier.match.MatchUiState.of(2, "Sarah", PlayerColor.WHITE, true, "r1bqkbnr/pppp1Qpp/2n5/4p3/4P3/8/PPPP1PPP/RNB1KBNR b KQkq - 0 3", 582_000, 541_000, moves),
                listOf("Essa dama saiu cedo demais e o peão de f7 estava protegido pelo rei. Antes de capturar, pergunte: quem defende a casa? Quer voltar o lance e procurar outro plano, ou seguir jogando para ver a resposta?"),
                app.chesstier.match.HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
                inPlaceOfMoveBar = if (withChoice) ({
                    Row(Modifier.fillMaxWidth().testTag("teaching-choice"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((label, primary) in listOf("Seguir jogando" to true, "Tentar de novo" to false, "Voltar meu lance" to false)) app.chesstier.ui.kit.DsButton(label, {}, Modifier.weight(1f), primary = primary)
                    }
                }) else null,
            ) { app.chesstier.ui.ChessBoardView(app.chesstier.chess.ChessGame.STARTING_PLACEMENT, PlayerColor.WHITE, null, null, androidx.compose.ui.Modifier.board()) }
        }

    @Composable
    private fun ReviewEndMatch() {
        val moves = listOf("f3", "e5", "g4", "Qh4#")
        app.chesstier.ui.match.MatchContent(
            app.chesstier.match.MatchUiState.of(2, "Sarah", PlayerColor.WHITE, false, "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3", 582_000, 541_000, moves),
            listOf("Foi aqui que a partida mudou contra você. Veja o lance que seguraria a posição."),
            app.chesstier.match.HistoryCursor(moves.size), gameOver = true, onBack = {}, onMenu = {}, onNavigate = {},
            aboveBoard = {
                androidx.compose.material3.Text("LANCE 2 DE 2 · 2. g4")
                app.chesstier.ui.ReviewDetailCard(app.chesstier.review.ReviewDetail(emptyList(), listOf("d4", "exd4", "Dxd4", "Cc6", "Dd1"), listOf("Dh4#"), 41.2, 0.0))
                app.chesstier.ui.ReviewButtons(hasPrevious = true, hasNext = true, onPrevious = {}, onNext = {}, onClose = {})
                app.chesstier.ui.GameOverBar(app.chesstier.game.GameOutcome("0-1", "xeque-mate"), onNewGame = {})
            },
        ) { app.chesstier.ui.ChessBoardView(app.chesstier.chess.ChessGame.STARTING_PLACEMENT, PlayerColor.WHITE, null, null, androidx.compose.ui.Modifier.board()) }
    }

    private val SCHOLAR_MATE_IN_ONE = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    private val lessonMatchUi = LessonMatchUi(
        name = "Sarah", elo = 125, kicker = "LIÇÃO 5 · PARTIDA PELO MEIO",
        speech = "Parou no meu carrinho? Pegamos a partida no meio, você tá na frente, mas não relaxa.",
        turn = "SUA VEZ · BRANCAS", placement = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R",
        theirClock = "10:00", yourClock = "10:00", footer = "LIÇÃO 5 DE 15",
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
    private fun cutTexts(nodes: List<SemanticsNode>, root: Rect, modal: Boolean): List<String> {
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
            // Clipped by something that is not a scroll or the screen (a bar of fixed height, a clipped box): boundsInRoot is
            // the part left after every parent clip, the real rect is position + size. Less than the real one = cut.
            val real = Rect(node.positionInRoot, Size(node.size.width.toFloat(), node.size.height.toFloat()))
            var expected: Rect? = intersect(real, root)
            for (s in scrolls) expected = expected?.let { intersect(it, s.boundsInRoot) }
            val sidewaysScroll = ancestors(node).any { it.config.contains(SemanticsProperties.HorizontalScrollAxisRange) }
            if (!sidewaysScroll && expected != null && expected.width * expected.height - visible.width * visible.height > 4f) {
                problems += "\"$text\": cortado por um contêiner pai (visível ${visible.width.toInt()}x${visible.height.toInt()} de ${expected.width.toInt()}x${expected.height.toInt()}px)"
            }
            // didOverflow* fires on plain texts here, so the cut is measured: widest line vs its box, text height vs its box, "…".
            val widest = (0 until layout.lineCount).maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
            val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            // layout.size is already clamped to the box by the constraints: the bottom of the last line is the real text height.
            val textBottom = if (layout.lineCount > 0) layout.getLineBottom(layout.lineCount - 1) else 0f
            if (widest > node.size.width + 1f || textBottom > node.size.height + 1f || ellipsized) {
                problems += "\"$text\": o texto não cabe na própria caixa (linha ${widest.toInt()} de ${node.size.width}px, altura ${textBottom.toInt()} de ${node.size.height}px, reticências=$ellipsized)"
            }
            // A single word on more than one line was broken in the middle ("Bul/let").
            if (layout.lineCount > 1 && layout.layoutInput.text.text.none { it.isWhitespace() }) problems += "\"$text\": palavra quebrada no meio em ${layout.lineCount} linhas"
            val b = node.boundsInRoot
            if (b.left < root.left - 1f || b.right > root.right + 1f) problems += "\"$text\": passa da borda lateral da tela"
            if (scrolls.isEmpty() && (b.top < root.top - 1f || b.bottom > root.bottom + 1f)) problems += "\"$text\": passa da borda de cima ou de baixo da tela"
            if (!modal) for (button in buttons) {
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
        val boards = mutableListOf<Rect>() // real (unclipped) rects: boundsInRoot is clipped by the scroll parent and hid the bug
        val problems = mutableListOf<String>()
        runSkikoComposeUiTest(size = Size(wDp * density, hDp * density), density = Density(density, fontScale)) {
            // Screens animate forever (typing bubble, pulses): the clock is stepped by hand, never waited to idle.
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it.boardRect() }) {
                    if (screen.direct != null) ChessTierTheme(night = night) { PaperBackground { screen.direct.invoke() } }
                    else ChessTierApp(facade, initialStack = screen.stack, introEnabled = false, skipWelcome = true, night = night)
                }
            }
            // Resources, puzzles and fichas load off the main thread: step frames until the board shows (at most ~20 s: the tactics bank is big).
            var step = 0
            while (step < 8 || (screen.board && boards.isEmpty() && step < 200)) { mainClock.advanceTimeBy(250); Thread.sleep(100); step++ }
            for (label in screen.taps) {
                // A button that is not there is a defect of the screen (it cannot be reached in landscape), not a crash of the test.
                if (onAllNodesWithText(label).fetchSemanticsNodes().isEmpty()) { problems += "botão \"$label\" não encontrado"; continue }
                onNodeWithText(label).performClick()
                repeat(10) { mainClock.advanceTimeBy(250); Thread.sleep(40) }
            }
            if (screen.lastButton != null) repeat(6) { onRoot().performTouchInput { swipe(start = androidx.compose.ui.geometry.Offset(width * screen.scrollAtX, height * (if (screen.scrollAtX == 0.5f) 0.9f else 0.6f)), end = androidx.compose.ui.geometry.Offset(width * screen.scrollAtX, height * 0.1f)) }; repeat(4) { mainClock.advanceTimeBy(250); Thread.sleep(30) } }
            for ((text, atX) in screen.endTexts) {
                repeat(6) { onRoot().performTouchInput { swipe(start = androidx.compose.ui.geometry.Offset(width * atX, height * 0.6f), end = androidx.compose.ui.geometry.Offset(width * atX, height * 0.15f)) }; repeat(4) { mainClock.advanceTimeBy(250); Thread.sleep(30) } }
                val rootNow = onRoot().fetchSemanticsNode().boundsInRoot
                val node = onAllNodes(SemanticsMatcher("text $text") { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(text) } == true }).fetchSemanticsNodes().firstOrNull()
                if (node == null) { problems += "texto \"$text\" não encontrado"; continue }
                val real = Rect(node.positionInRoot, Size(node.size.width.toFloat(), node.size.height.toFloat()))
                var area = rootNow
                for (sc in ancestors(node).filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }) area = intersect(area, sc.boundsInRoot) ?: area
                if (real.bottom > area.bottom + 1f || real.top < area.top - 1f) problems += "texto \"$text\" cortado no fim da rolagem (texto $real, área visível $area)"
            }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            if (screen.lastButton != null) {
                val btn = onAllNodesWithText(screen.lastButton).fetchSemanticsNodes().firstOrNull()
                if (btn == null) problems += "botão \"${screen.lastButton}\" não encontrado"
                else {
                    val real = Rect(btn.positionInRoot, Size(btn.size.width.toFloat(), btn.size.height.toFloat()))
                    if (real.bottom > root.bottom + 1f || btn.boundsInRoot.height < real.height - 1f) problems += "botão \"${screen.lastButton}\" cortado na borda de baixo (botão $real, tela $root)"
                }
            }
            val nodes = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            for (label in screen.wholeButtons) {
                val btn = onAllNodes(SemanticsMatcher("button $label") { n -> n.config.getOrNull(SemanticsProperties.Role) == Role.Button && n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true }).fetchSemanticsNodes().firstOrNull()
                if (btn == null) { problems += "botão \"$label\" não encontrado"; continue }
                val real = Rect(btn.positionInRoot, Size(btn.size.width.toFloat(), btn.size.height.toFloat()))
                if (btn.boundsInRoot.height < real.height - 1f || real.bottom > root.bottom + 1f) problems += "botão \"$label\" cortado sem rolar (visível ${btn.boundsInRoot.height.toInt()} de ${real.height.toInt()}px)"
            }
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
            if (screen.choiceTag != null && board != null) {
                val bar = onAllNodesWithTag(screen.choiceTag, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot
                if (bar == null) problems += "painel \"${screen.choiceTag}\" não apareceu"
                else if (intersect(bar, board) != null) problems += "o painel de ensino cobre o tabuleiro (painel $bar, tabuleiro $board)"
                else if (bar.bottom > root.bottom + 1f || bar.right > root.right + 1f) problems += "o painel de ensino passa da borda da tela"
            }
            if (screen.bubbleStart != null) {
                // #649: the teaching bubble must exist, be on screen and not be cut (cutTexts below checks the cut).
                val bubble = nodes.filter { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(screen.bubbleStart) } == true }
                if (bubble.isEmpty()) problems += "o texto do balão \"${screen.bubbleStart}\" não está na árvore de acessibilidade"
                else if (bubble.none { it.config.contains(SemanticsActions.GetTextLayoutResult) && intersect(it.boundsInRoot, root) != null }) problems += "o balão \"${screen.bubbleStart}\" está fora da tela"
                else if (bubble.none { b -> b.boundsInRoot.height > 8f && ancestors(b).filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }.none { intersect(b.boundsInRoot, it.boundsInRoot) == null } }) problems += "o balão \"${screen.bubbleStart}\" está fora da área visível"
            }
            problems += cutTexts(nodes, root, screen.modal)
            val image = onRoot().captureToImage().asSkiaBitmap().let { Image.makeFromBitmap(it) }
            File(out, "$tag.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")).bytes)
        }
        return problems.map { "$tag: $it" }
    }

    @Test
    fun noBoardTallerThanTheScreenAndNoTextCut() {
        val failures = buildList {
            // LANDSCAPE_ONLY=a,b limits the run to screens whose name contains one of them (quick local checks, mutations); CI runs all.
            val only = System.getenv("LANDSCAPE_ONLY")?.split(',')?.filter { it.isNotBlank() }
            for (screen in screens.filter { only == null || only.any { o -> o in it.name } }) for (w in (System.getenv("LANDSCAPE_W")?.split(',')?.map { it.toInt() } ?: listOf(640, 800))) for (font in listOf(1f, 1.3f)) for (night in listOf(false, true)) {
                addAll(check(screen, w, System.getenv("LANDSCAPE_H")?.toInt() ?: 360, font, night))
            }
        }
        assertTrue(failures.isEmpty(), "paisagem com defeito (${failures.size}):\n" + failures.joinToString("\n"))
    }
}
