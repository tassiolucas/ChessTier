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
import app.chesstier.gate.LayoutChecks
import java.io.File
import kotlin.random.Random
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private const val BUBBLE_START = "Essa dama saiu cedo"

/** #763: how long a screen may take to load before it counts as "no board" / "button missing" (a loaded CI runner, not a defect). */
private const val LOAD_DEADLINE_MS = 120_000L

/**
 * #570: every screen with a board and every setup screen in landscape (640×360 and 800×360 dp), font 1× and 1.3×, day and night.
 * The test FAILS when a board is taller than the screen (or does not use its height) or when any text is cut: its layout
 * overflows (width, height or ellipsis), it crosses the screen edge, or a button covers it. The prints go to
 * `docs/design/570-paisagem/` for the review.
 *
 * AC-LAY-01. Split by area into `Landscape*ScreenshotTest` (one @Test per screen: the watchdog times each screen, and the classes spread over the CI shards).
 */
@OptIn(ExperimentalTestApi::class)
abstract class LandscapeScreenshotSupport {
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
        /** #632 (AC-LAY-13): tags that must be whole on screen WITHOUT scrolling, in the visible area of every scroll parent and clear of the choice bar (the player's line with his clock). */
        val wholeTags: List<String> = emptyList(),
        /** #670: (text, fraction of the width) pairs: the panel at that x is scrolled to the end and the text must then be whole inside every scroll area and the screen. */
        val endTexts: List<Pair<String, Float>> = emptyList(),
        val setup: suspend (TrainingFacade) -> Unit = {},
    )

    private fun full(vararg screens: Destination.FullScreen) = BackStack(screens = screens.toList())

    private val screens = listOf(
        Screen("partida-livre", full(Destination.Match()), board = true) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        // #632: the coach explaining a teaching moment is a long bubble; in landscape at 1.3x it must show whole (the panel scrolls).
        Screen("partida-balao-longo", full(Destination.Match()), board = true, wholeTags = listOf("player-row"), direct = { LongBubbleMatch(withChoice = false) }),
        // #648: the same match with the teaching-moment panel open: the three buttons must not cover the board.
        Screen("partida-ensino-painel", full(Destination.Match()), board = true, choiceTag = "teaching-choice", bubbleStart = BUBBLE_START, wholeTags = listOf("player-row"), direct = { LongBubbleMatch(withChoice = true) }),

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
        Screen("videos-dos-tutores", full(Destination.TutorVideos), board = false),
        Screen("escolher-tabuleiro", full(Destination.BoardPicker), board = false),
        Screen("boas-vindas", full(Destination.Welcome), board = false),
        Screen("partida-livre-configurar", full(Destination.FreeSetup), board = false, lastButton = "Rápido", scrollAtX = 0.75f, endTexts = listOf("Elo 1" to 0.25f)),
        // #570, QA round 2: screens whose code changed and had no print or test.
        Screen("licao-exercicio", full(Destination.Lesson("sarah", "sarah_1")), board = true),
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
        // AC-TRE-01 / AC-LAY-01: Treino livre abre na lista de erros por tema (#694, sem tabuleiro); tocar em "Revisar tudo" abre a posição, com o tabuleiro pela altura.
        Screen("treino-livre-lista", full(Destination.LessonReview), board = false) { it.reportMistake(MistakeOrigin.GAME, SCHOLAR_MATE_IN_ONE, "h5f7", "Sarah", "Erro grave na partida") },
        Screen("treino-livre", full(Destination.LessonReview), board = true, taps = listOf("Revisar tudo (1)")) { it.reportMistake(MistakeOrigin.GAME, SCHOLAR_MATE_IN_ONE, "h5f7", "Sarah", "Erro grave na partida") },
        Screen("jogo-livre-aba", BackStack(tab = Destination.FreePlay), board = true) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        // #521 (AC-LAY-01): o desafio do tutor do andar (Raffi, falas do #900): a partida com o tabuleiro pela altura e a tela "Desafiar Raffi" (rematch = quadro final).
        Screen("desafio-tutor-partida", full(Destination.Match("raffi")), board = true, wholeTags = listOf("player-row")) { it.beginChallenge(2); it.startGame(PlayerColor.WHITE, "raffi"); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        Screen("desafio-tutor-abertura", full(Destination.Match()), board = false, wholeButtons = listOf("Desafiar Raffi"), direct = { FullScreenFrame({}) { app.chesstier.intro.IntroTimeline().let { t -> app.chesstier.ui.intro.IntroFrame(app.chesstier.journey.Roster.byId("raffi")!!, t.stateAt(t.durationMs), rematch = false, onChallenge = {}) } } }),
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

    /** #763: prova por injeção de atraso: LANDSCAPE_INJECT_LOAD_DELAY_MS atrasa o carregamento de puzzles e pacotes, como uma CI carregada. */
    private val injectedLoadDelayMs = System.getenv("LANDSCAPE_INJECT_LOAD_DELAY_MS")?.toLong() ?: 0L

    private fun facade(lessonsDone: Int = 0) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        progress = InMemoryProgressRepository().also { repo ->
            if (lessonsDone > 0) runBlocking { repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = lessonsDone, firstSteps = true)) }
        },
        puzzleBankLoader = if (injectedLoadDelayMs > 0) app.chesstier.puzzle.PuzzleBankLoader(read = { kotlinx.coroutines.delay(injectedLoadDelayMs); createPuzzleBankLoaderRead() }, dispatcher = kotlinx.coroutines.Dispatchers.Default) else createPuzzleBankLoader(), lessonPacks = { if (injectedLoadDelayMs > 0) kotlinx.coroutines.delay(injectedLoadDelayMs); readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps() } }

    private fun intersect(a: Rect, b: Rect) = LayoutChecks.intersect(a, b)

    private fun ancestors(node: SemanticsNode) = LayoutChecks.ancestors(node)

    private fun cutTexts(nodes: List<SemanticsNode>, root: Rect, modal: Boolean) = LayoutChecks.cutTexts(nodes, root, modal)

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
            // #763: waits on the STATE (board reported, button composed) with a generous deadline, never on a fixed number of frames:
            // a loaded CI runner took longer than the old 20 s / zero wait and the screen was judged "without board" / "button missing".
            repeat(8) { mainClock.advanceTimeBy(250) }
            if (screen.board) awaitState(LOAD_DEADLINE_MS) { boards.isNotEmpty() }
            for (label in screen.taps) {
                // A button that is not there (after the screen had time to load) is a defect of the screen, not a crash of the test.
                if (!awaitState(LOAD_DEADLINE_MS) { onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }) { problems += "botão \"$label\" não encontrado"; continue }
                // A button under the fold of a scrolling panel is reached the way a person does: scroll to it, then tap.
                repeat(3) { onRoot().performTouchInput { swipe(start = androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.7f), end = androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.1f)) }; repeat(3) { mainClock.advanceTimeBy(250); Thread.sleep(30) } }
                onNodeWithText(label).performClick()
                repeat(10) { mainClock.advanceTimeBy(250); Thread.sleep(40) }
            }
            if (screen.lastButton != null) repeat(6) { onRoot().performTouchInput { swipe(start = androidx.compose.ui.geometry.Offset(width * screen.scrollAtX, height * (if (screen.scrollAtX == 0.5f) 0.9f else 0.6f)), end = androidx.compose.ui.geometry.Offset(width * screen.scrollAtX, height * 0.1f)) }; repeat(4) { mainClock.advanceTimeBy(250); Thread.sleep(30) } }
            for ((text, atX) in screen.endTexts) {
                repeat(6) { onRoot().performTouchInput { swipe(start = androidx.compose.ui.geometry.Offset(width * atX, height * 0.6f), end = androidx.compose.ui.geometry.Offset(width * atX, height * 0.15f)) }; repeat(4) { mainClock.advanceTimeBy(250); Thread.sleep(30) } }
                val rootNow = onRoot().fetchSemanticsNode().boundsInRoot
                // The same word can sit twice on a screen (a summary row above, the real button below): it is enough that one of them is whole and visible at the end.
                val matches = onAllNodes(SemanticsMatcher("text $text") { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(text) } == true }).fetchSemanticsNodes()
                if (matches.isEmpty()) { problems += "texto \"$text\" não encontrado"; continue }
                val cut = matches.map { node ->
                    val real = Rect(node.positionInRoot, Size(node.size.width.toFloat(), node.size.height.toFloat()))
                    var area = rootNow
                    for (sc in ancestors(node).filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }) area = intersect(area, sc.boundsInRoot) ?: area
                    if (real.bottom > area.bottom + 1f || real.top < area.top - 1f) "texto \"$text\" cortado no fim da rolagem (texto $real, área visível $area)" else null
                }
                if (cut.all { it != null }) problems += cut.first()!!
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
            for (wanted in if (wDp >= 800) screen.wholeTags else emptyList()) { // 640 dp: narrow panel, the bust stacks over the bubble (#649)
                val node = onAllNodesWithTag(wanted, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
                if (node == null) { problems += "\"$wanted\" não apareceu"; continue }
                val real = Rect(node.positionInRoot, Size(node.size.width.toFloat(), node.size.height.toFloat()))
                var area = root
                for (sc in ancestors(node).filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }) area = intersect(area, sc.boundsInRoot) ?: area
                val bar = screen.choiceTag?.let { t -> onAllNodesWithTag(t, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot }
                if (real.top < area.top - 1f || real.bottom > area.bottom + 1f || (bar != null && real.bottom > bar.top + 1f)) problems += "\"$wanted\" cortado sem rolar (linha $real, área visível $area, painel de ensino ${bar})"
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

    /** Steps the virtual clock until [cond] holds (loads run off the main thread, in real time) or [deadlineMs] passes; false = deadline. */
    private fun androidx.compose.ui.test.SkikoComposeUiTest.awaitState(deadlineMs: Long, cond: () -> Boolean): Boolean {
        val end = System.nanoTime() + deadlineMs * 1_000_000
        while (!cond()) {
            if (System.nanoTime() > end) return false
            mainClock.advanceTimeBy(50)
            java.util.concurrent.locks.LockSupport.parkNanos(5_000_000)
        }
        return true
    }

    /** Every screen of the list, by name: [LandscapeScreenListTest] checks that the area classes cover all of them, once. */
    internal fun allScreenNames() = screens.map { it.name }

    /** One screen in every width, font and day/night. LANDSCAPE_W / LANDSCAPE_H narrow a local run; CI runs all. */
    protected fun verify(name: String, sizes: List<Pair<Int, Int>> = listOf(640 to 360, 800 to 360)) {
        val screen = screens.single { it.name == name }
        val envW = System.getenv("LANDSCAPE_W")?.split(',')?.map { it.toInt() }
        val envH = System.getenv("LANDSCAPE_H")?.toInt()
        val failures = buildList {
            for ((w, h) in if (envW != null || envH != null) (envW ?: sizes.map { it.first }).map { it to (envH ?: 360) } else sizes) for (font in listOf(1f, 1.3f)) for (night in listOf(false, true)) {
                addAll(check(screen, w, h, font, night))
            }
        }
        assertTrue(failures.isEmpty(), "paisagem com defeito (${failures.size}):\n" + failures.joinToString("\n"))
    }
}

/** The real puzzle-bank read, for the delay injection (#763). */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
private suspend fun createPuzzleBankLoaderRead(): String = app.chesstier.resources.Res.readBytes(PUZZLES_PATH).decodeToString()
