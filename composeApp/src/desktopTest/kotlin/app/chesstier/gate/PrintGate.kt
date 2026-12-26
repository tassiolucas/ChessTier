package app.chesstier.gate

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalBoardProbe
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.boardRect
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.readLessonPack
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** A window the app is shown in: size in dp and the system font scale. */
internal enum class Viewport(val slug: String, val w: Int, val h: Int, val font: Float) {
    PORTRAIT("retrato", 360, 800, 1f),
    LANDSCAPE("paisagem", 800, 360, 1f),
    PORTRAIT_BIG_FONT("retrato-fonte13", 360, 800, 1.3f),
    LANDSCAPE_BIG_FONT("paisagem-fonte13", 800, 360, 1.3f),
}

/** Outcome of one print, written as JSON for the gallery (`scripts/qa/prints-gallery.py`). */
internal class CaseResult(
    val screen: String, val tab: String, val state: String, val viewport: Viewport,
    val problems: List<String>, val known: List<String>, val golden: Golden.Result?, val goldenEnd: Golden.Result?,
) {
    val key get() = "$screen/$state/${viewport.slug}"
    val failed get() = problems.isNotEmpty() || (golden != null && golden.verdict in FAILING) || (goldenEnd != null && goldenEnd.verdict in FAILING)

    companion object { val FAILING = setOf(Golden.Verdict.MISSING, Golden.Verdict.DIFFERENT, Golden.Verdict.SIZE) }
}

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
internal object PrintGate {
    private const val DENSITY = 1f
    private const val STABLE_FRAMES = 6
    private const val MAX_SETTLE_STEPS = 60
    private const val REACH_TIMEOUT_MS = 120_000L
    const val BOARD_MAX_STEPS = 600 // ~60 s de relógio real a 100 ms por quadro (era 200, ~20 s, estourado sob carga)

    /**
     * AC-REL-09 (#898): espera, por condição, o tabuleiro da tela aparecer (puzzles e fichas carregam fora da thread principal).
     * [step] avança um quadro. Se [loaded] não ficar verdadeira em [maxSteps] passos, FALHA com mensagem clara: tirar o print assim
     * geraria uma imagem sem tabuleiro (~49% dos pixels diferentes da golden) que só apareceria como diferença de golden.
     */
    fun awaitBoard(maxSteps: Int, step: () -> Unit, loaded: () -> Boolean): Int {
        var n = 0
        while (!loaded()) {
            check(n < maxSteps) { "tabuleiro não carregou em $maxSteps passos" }
            step(); n++
        }
        return n
    }

    /** Game clock frozen: the print never shows a tick (clock and avatar are fixed in the gate, #682). */
    private const val FROZEN_NOW_MS = 1_800_000_000_000L
    private const val GATE_ENGINE_SEED = 1
    private const val GATE_DECISION_TIMEOUT_MS = 120_000L
    private const val GATE_DIRECTOR_SEED = 1
    val reports = File("build/reports/prints")
    private val knownFile = File(Golden.dir, "known-issues.txt")
    private val recordKnown = System.getProperty("prints.baseline") == "true"
    private val knownIssues: Set<String> = if (knownFile.exists()) knownFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.toSet() else emptySet()
    private val newKnown = mutableListOf<String>()

    private fun facade(screen: GateScreen) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        // Uma semente por componente (#741): o lance ao acaso do adversário e o diretor de comentários não dividem o mesmo fluxo de sorteios.
        engineRandom = Random(GATE_ENGINE_SEED), directorRandom = Random(GATE_DIRECTOR_SEED),
        progress = InMemoryProgressRepository().also { repo ->
            runBlocking {
                if (screen.lessonsDone > 0) repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = screen.lessonsDone, firstSteps = true))
                screen.journey?.let { repo.saveJourney(it) }
            }
        },
        // AC-REL-09: o adversário espera o diretor decidir o lance por até 3 s de relógio real; sob carga a análise passa disso, ele responde
        // sem a decisão e a fala ("Saímos da teoria") se perde. No gate a espera é folgada: o resultado não depende da velocidade do runner.
        decisionTimeoutMs = GATE_DECISION_TIMEOUT_MS,
        gameTime = { FROZEN_NOW_MS }, reactionTime = { FROZEN_NOW_MS }, puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps(); screen.setup(it) } }

    private fun SkikoComposeUiTest.step(times: Int, sleepMs: Long = 40) = repeat(times) { mainClock.advanceTimeBy(250); Thread.sleep(sleepMs) }

    /** Scrolls every vertical scroll area to its end: the accessibility ScrollBy action first, a swipe when that does not move it. */
    private fun SkikoComposeUiTest.scrollEverythingToEnd(): Boolean {
        var moved = false
        fun areas() = onAllNodes(SemanticsMatcher("vscroll") { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }).fetchSemanticsNodes()
        fun atEnd(index: Int): Boolean {
            val range = areas().getOrNull(index)?.config?.get(SemanticsProperties.VerticalScrollAxisRange) ?: return true
            return range.maxValue() <= 0f || range.value() >= range.maxValue() - 1f
        }
        for (index in areas().indices) {
            repeat(8) {
                if (atEnd(index)) return@repeat
                val node = areas()[index]
                moved = true
                runOnUiThread { node.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, 100_000f) }
                step(4, 30)
                if (!atEnd(index)) {
                    val b = areas()[index].boundsInRoot
                    // Start on the right margin, never at the middle: over the history "‹" (landscape) the touch leaves it highlighted in the print.
                    val x = b.right - 6f
                    onRoot().performTouchInput { swipe(Offset(x, b.top + b.height * 0.85f), Offset(x, b.top + b.height * 0.15f)) }
                    step(4, 30)
                }
            }
        }
        return moved
    }

    /**
     * The opponent's reply and the coach's face arrive off the main thread, at the speed of the runner. Steps frames until the print
     * (and the face) is the same [STABLE_FRAMES] times in a row, so a slow runner prints the same as a fast one (#682). Capped: a
     * screen that animates forever is captured as it is.
     */
    private fun SkikoComposeUiTest.settle(facade: TrainingFacade) {
        var last: List<Any?>? = null
        var same = 0
        for (i in 0 until MAX_SETTLE_STEPS) {
            val now = listOf(facade.expression.value, png(this).contentHashCode())
            same = if (now == last) same + 1 else 0
            if (same >= STABLE_FRAMES) return
            last = now
            mainClock.advanceTimeBy(250); Thread.sleep(100)
        }
    }

    /**
     * AC-REL-09: waits (stepping the clock, no fixed sleep) until the facade shows the final state of the game: every move played,
     * the board on the expected placement and the coach's balloon the expected one. Under load the opponent's reply, the placement
     * mirror and the balloon land late, and a print taken on "the image stopped changing" caught the start position. Fails loud on timeout.
     */
    private fun SkikoComposeUiTest.awaitReached(facade: TrainingFacade, reach: Reach) {
        val deadline = System.nanoTime() + REACH_TIMEOUT_MS * 1_000_000
        while (!reach.reachedBy(facade)) {
            check(System.nanoTime() < deadline) { "estado final do print não alcançado em ${REACH_TIMEOUT_MS / 1000} s: ${reach.describe(facade)}" }
            mainClock.advanceTimeBy(250); Thread.sleep(20)
        }
        mainClock.advanceTimeBy(250) // one more frame: the UI reads the same flows
    }

    private fun png(test: SkikoComposeUiTest): ByteArray =
        (Image.makeFromBitmap(test.onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")).bytes

    /**
     * Um print sai sempre com o livro de aberturas embutido, que é o das goldens: o livro completo (Lichess) é estado do processo e
     * qualquer teste do shard que monte o redator padrão o instala antes do gate, o que muda o balão ("Isso é a Defesa Pirc." no lugar de
     * "Saímos da teoria", AC-REL-09, #741). Espera a carga em andamento acabar, para ela não pousar no meio do print, e devolve o que havia.
     */
    fun <T> withPinnedOpeningBook(block: () -> T): T {
        runBlocking { app.chesstier.ui.awaitOpeningBook() }
        return app.chesstier.analysis.OpeningBook.withEmbeddedBook(block)
    }

    fun run(screen: GateScreen, tab: String, vp: Viewport, night: Boolean = false): CaseResult =
        withPinnedOpeningBook { runCase(screen, tab, vp, night) }

    /**
     * Raw print of [screen] at any size (the docs prints of a visual change, e.g. docs/screenshots/raffi-oficial): same setup and settling as the
     * gate, but no layout checks and no golden. Returns the PNG of the top of the screen.
     */
    fun capture(screen: GateScreen, w: Int, h: Int, night: Boolean, scrollToTag: String? = null): ByteArray = withPinnedOpeningBook {
        val facade = facade(screen)
        val boards = mutableListOf<Rect>()
        var png: ByteArray? = null
        runSkikoComposeUiTest(size = Size(w * DENSITY, h * DENSITY), density = Density(DENSITY, 1f)) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it.boardRect() }, app.chesstier.ui.academy.tactics.LocalDailyEpochDay provides FROZEN_NOW_MS / 86_400_000L) {
                    if (screen.direct != null) ChessTierTheme(night = night) { PaperBackground { screen.direct.invoke() } }
                    else ChessTierApp(facade, initialStack = checkNotNull(screen.stack), introEnabled = false, skipWelcome = true, night = night, reduceMotion = true)
                }
            }
            val frame = { mainClock.advanceTimeBy(250); Thread.sleep(100) }
            repeat(8) { frame() }
            if (screen.board && screen.taps.isEmpty()) awaitBoard(BOARD_MAX_STEPS, frame) { boards.isNotEmpty() }
            for (label in screen.taps) { check(onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()) { "botão \"$label\" não encontrado" }; onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick); step(10) }
            if (screen.taps.isNotEmpty() && screen.board) awaitBoard(BOARD_MAX_STEPS, frame) { boards.isNotEmpty() }
            if (screen.awaitsOpponent) { screen.reaches?.let { awaitReached(facade, it) }; settle(facade) }
            if (scrollToTag == "@end") scrollEverythingToEnd()
            else if (scrollToTag != null) {
                // Lazy lists compose an item only near the viewport: scroll in steps until the tagged node has a size, then put it at the top.
                fun area() = onAllNodes(SemanticsMatcher("vscroll") { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }).fetchSemanticsNodes()
                    .maxByOrNull { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }!!
                fun target() = onAllNodesWithTag(scrollToTag, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot
                fun scrollBy(dy: Float) { runOnUiThread { area().config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, dy) }; step(4, 30) }
                var guard = 0
                while ((target()?.width ?: 0f) <= 0f && guard++ < 20) scrollBy(area().boundsInRoot.height * 0.6f)
                target()?.let { scrollBy(it.top - area().boundsInRoot.top - 40f) }
            }
            repeat(6) { frame() }
            png = png(this)
        }
        checkNotNull(png)
    }

    private fun runCase(screen: GateScreen, tab: String, vp: Viewport, night: Boolean): CaseResult {
        val facade = facade(screen)
        val boards = mutableListOf<Rect>()
        val problems = mutableListOf<String>()
        var top: ByteArray? = null
        var end: ByteArray? = null
        runSkikoComposeUiTest(size = Size(vp.w * DENSITY, vp.h * DENSITY), density = Density(DENSITY, vp.font)) {
            // Screens animate forever (typing bubble, pulses): the clock is stepped by hand, never waited to idle.
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it.boardRect() }, app.chesstier.ui.academy.tactics.LocalDailyEpochDay provides FROZEN_NOW_MS / 86_400_000L) {
                    if (screen.direct != null) ChessTierTheme(night = night) { PaperBackground { screen.direct.invoke() } }
                    else ChessTierApp(facade, initialStack = checkNotNull(screen.stack), introEnabled = false, skipWelcome = true, night = night, reduceMotion = true)
                }
            }
            // Resources, puzzles and fichas load off the main thread: step frames until the board shows (at most ~20 s).
            val frame = { mainClock.advanceTimeBy(250); Thread.sleep(100) }
            repeat(8) { frame() }
            if (screen.board && screen.taps.isEmpty()) awaitBoard(BOARD_MAX_STEPS, frame) { boards.isNotEmpty() }
            for (label in screen.taps) {
                if (onAllNodesWithText(label).fetchSemanticsNodes().isEmpty()) { problems += "botão \"$label\" não encontrado"; continue }
                // Other screens keep the pointer click (their goldens carry its hover state); "Revisar tudo" sits below the fold in landscape, where only the semantic click action reaches it.
                if (screen.id == "mistake-review") onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick) else onNodeWithText(label).performClick()
                step(10)
            }
            if (screen.taps.isNotEmpty() && screen.board) awaitBoard(BOARD_MAX_STEPS, frame) { boards.isNotEmpty() }
            if (screen.awaitsOpponent) {
                screen.reaches?.let { awaitReached(facade, it) }
                settle(facade)
            }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            fun inspect(scrolledToEnd: Boolean) {
                val unmerged = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
                val merged = onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes()
                problems += LayoutChecks.cutTexts(unmerged, root, screen.modal)
                problems += LayoutChecks.touchTargets(merged, root, DENSITY)
                // #832: the landscape board is as tall as the screen and never taller (portrait may scroll to it, by the Dono's decision #734).
                if (vp.w > vp.h && !scrolledToEnd) problems += LayoutChecks.boardFits(boards, root)
                if (scrolledToEnd) problems += LayoutChecks.endOfScroll(merged, root, screen.modal)
            }
            inspect(scrolledToEnd = false)
            top = png(this)
            if (scrollEverythingToEnd()) {
                inspect(scrolledToEnd = true)
                end = png(this)
            } else inspect(scrolledToEnd = true) // nothing scrolls: the fixed layout is checked against bars once more
        }
        val rel = "${screen.id}/${screen.state}-${vp.slug}"
        val shot = File(reports, "shots/$rel.png").also { it.parentFile.mkdirs() }.also { it.writeBytes(checkNotNull(top)) }
        val golden = Golden.compare("$rel.png", checkNotNull(top), File(reports, "diff/$rel.png"), File(reports, "golden/$rel.png"))
        val goldenEnd = end?.let { e ->
            File(reports, "shots/$rel-fim.png").also { it.parentFile.mkdirs() }.writeBytes(e)
            Golden.compare("$rel-fim.png", e, File(reports, "diff/$rel-fim.png"), File(reports, "golden/$rel-fim.png"))
        }
        check(shot.exists())
        val keyed = problems.distinct().map { "$rel: $it" }
        if (recordKnown) newKnown += keyed
        val (known, fresh) = keyed.partition { recordKnown || it in knownIssues }
        return CaseResult(screen.id, tab, screen.state, vp, fresh.map { it.removePrefix("$rel: ") }, known.map { it.removePrefix("$rel: ") }, golden, goldenEnd)
            .also { writeJson(it, end != null) }
    }

    fun finish() {
        if (recordKnown) {
            knownFile.parentFile.mkdirs()
            val all = (knownIssues + newKnown).toSortedSet()
            knownFile.writeText("# Defeitos de layout conhecidos (aceitos até serem corrigidos). Regravar: -PbaselineKnown. Cada linha: tela/estado/viewport: problema.\n" + all.joinToString("\n") + "\n")
        }
    }

    private fun esc(s: String) = buildString { for (c in s) when (c) { '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); else -> append(c) } }

    private fun writeJson(r: CaseResult, hasEnd: Boolean) {
        val dir = File(reports, "data").also { it.mkdirs() }
        fun g(x: Golden.Result?) = if (x == null) "null" else "{\"verdict\":\"${x.verdict}\",\"fraction\":${x.differentFraction},\"message\":\"${esc(x.message)}\"}"
        fun l(xs: List<String>) = xs.joinToString(",", "[", "]") { "\"${esc(it)}\"" }
        File(dir, "${r.screen}__${r.state}__${r.viewport.slug}.json").writeText(
            "{\"screen\":\"${r.screen}\",\"tab\":\"${esc(r.tab)}\",\"state\":\"${r.state}\",\"viewport\":\"${r.viewport.slug}\"," +
                "\"w\":${r.viewport.w},\"h\":${r.viewport.h},\"font\":${r.viewport.font},\"hasEnd\":$hasEnd,\"failed\":${r.failed}," +
                "\"problems\":${l(r.problems)},\"known\":${l(r.known)},\"golden\":${g(r.golden)},\"goldenEnd\":${g(r.goldenEnd)}}",
        )
    }
}
