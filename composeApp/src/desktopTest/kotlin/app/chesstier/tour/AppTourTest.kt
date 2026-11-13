package app.chesstier.tour

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.MatchStack
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.navigation.BackStack
import app.chesstier.training.LessonBank
import app.chesstier.training.LessonCatalog
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.createDefaultCoachWriter
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test

/** Opponent for the tour: plays [script] in order, then the first legal move. Steps refill it after a takeback. */
private class TourOpponent(script: List<String>) : ChessEngine {
    val script = ArrayDeque(script)
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        script.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** One scripted walk through the app: a fresh app and facade, so a crash cannot poison the steps that follow. */
private class LegDef(
    val stack: BackStack,
    val script: List<String>,
    val startGame: Boolean,
    val body: Driver.() -> Unit,
)

/** What a player does, as clicks on the real `ChessTierApp`. */
@OptIn(ExperimentalTestApi::class)
private class Driver(
    val ui: SkikoComposeUiTest,
    private val rec: TourRecorder,
    val opponent: TourOpponent,
    val facade: TrainingFacade,
) {
    fun step(slug: String, title: String, knownDefect: String? = null, action: Driver.() -> Unit) =
        rec.step(slug, title, knownDefect) { action() }

    /** Real-time wait: the test clock does not advance while the app waits for I/O, so waitUntil never times out. */
    private fun until(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 15_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "timed out waiting for a node" }
            Thread.sleep(50)
            ui.mainClock.advanceTimeBy(32)
        }
    }

    /**
     * Lets recomposition, animations and async resource loading catch up. The clock is advanced by hand
     * (autoAdvance is off) because waitForIdle spins on the app's endless animations and renders every frame.
     */
    fun settle() {
        ui.mainClock.advanceTimeBy(48)
        Thread.sleep(100)
        ui.mainClock.advanceTimeBy(48)
    }

    private fun texts(text: String, substring: Boolean) = ui.onAllNodesWithText(text, substring = substring)
    fun has(text: String, substring: Boolean = false) = texts(text, substring).fetchSemanticsNodes().isNotEmpty()

    fun await(text: String, substring: Boolean = false) {
        until { has(text, substring) }
        settle()
    }

    /** Clicks the visible part of the node: some buttons sit a few pixels past the window edge, so their center is off-screen. */
    private fun clickInside(node: SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        // A dialog adds a second root, so ask every root and use the tallest.
        val rootHeight = ui.onAllNodes(isRoot()).fetchSemanticsNodes().maxOf { it.size.height }
        val y = minOf(bounds.center.y, rootHeight - 4f).coerceAtLeast(bounds.top + 1f)
        node.performTouchInput { click(Offset(bounds.center.x - bounds.left, y - bounds.top)) }
    }

    fun tap(text: String, substring: Boolean = false) {
        await(text, substring)
        clickInside(texts(text, substring).onFirst())
        settle()
    }

    fun tapDescription(description: String) {
        until { ui.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty() }
        clickInside(ui.onAllNodes(hasContentDescription(description)).onFirst())
        settle()
    }

    /** Taps [from] then [to] on the board; [flip] is true when the player has the black pieces. */
    fun move(from: String, to: String, flip: Boolean = false) {
        until { ui.onAllNodes(androidx.compose.ui.test.hasTestTag("chess-board")).fetchSemanticsNodes().isNotEmpty() }
        val size = ui.onNodeWithTag("chess-board").fetchSemanticsNode().size
        val cell = size.width / 8f
        fun center(square: String): Offset {
            val file = square[0] - 'a'
            val rank = square[1] - '0'
            val col = if (flip) 7 - file else file
            val row = if (flip) rank - 1 else 8 - rank
            return Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
        }
        ui.onNodeWithTag("chess-board").performTouchInput { click(center(from)) }
        settle()
        ui.onNodeWithTag("chess-board").performTouchInput { click(center(to)) }
        settle()
    }

    /** Waits until the opponent has answered and it is the player's turn again. */
    fun awaitMyTurn() {
        Thread.sleep(500)
        await("SUA VEZ", substring = true)
    }

    fun openMenu() {
        tapDescription("Opções da partida")
        await("Seu jogo")
    }
}

/**
 * Drives the whole app (`ChessTierApp`) like a player, by clicking: every tab and destination, the match menu,
 * a few moves, review and insignia, in day and night. Each step leaves `NN-slug.png` in
 * `build/tour/{day,night}/`, and `build/tour/index.html` shows both side by side.
 *
 * Run: `./gradlew :composeApp:desktopTest --tests '*AppTour*'`. Set `TOUR_STRICT=1` to make known defects fail.
 */
@OptIn(ExperimentalTestApi::class)
class AppTourTest {
    private val root = File("build/tour")
    private val strict = System.getenv("TOUR_STRICT") == "1"

    @Test fun tourDay() = tour(night = false)

    @Test fun tourNight() = tour(night = true)

    private var capture: (File) -> Unit = {}

    private fun tour(night: Boolean) {
        val mode = if (night) "night" else "day"
        val started = System.nanoTime()
        val dir = File(root, mode).apply { deleteRecursively() }
        val rec = TourRecorder(dir, strict) { file -> capture(file) }
        for (leg in legs()) runLeg(night, rec, leg)
        rec.save()
        val seconds = (System.nanoTime() - started) / 1_000_000_000
        File(dir, "timing.txt").writeText("$seconds s")
        TourGallery.write(root, "Duração do tour ($mode): $seconds s")
        println("TOUR $mode: ${rec.steps.size} steps in $seconds s")
        rec.assertNoFailures()
    }

    private fun newFacade(opponent: TourOpponent) = TrainingFacade(
        random = Random(1),
        board = MockChessnutBoard(),
        engine = opponent,
        progress = InMemoryProgressRepository(),
        sessions = SessionRepository(InMemoryKeyValueStore()),
        writer = createDefaultCoachWriter(Random(1001)),
    )

    private fun runLeg(night: Boolean, rec: TourRecorder, leg: LegDef) {
        val opponent = TourOpponent(leg.script)
        val facade = newFacade(opponent)
        runBlocking {
            facade.initialize()
            facade.setCoach("lia")
            facade.setTeachMode(TeachMode.NEVER)
            if (leg.startGame) facade.startGame(PlayerColor.WHITE)
        }
        var aborted = false
        try {
            runSkikoComposeUiTest(size = Size(412 * 1.5f, 1000 * 1.5f), density = Density(1.5f)) {
                capture = { file -> file.writeBytes(png(this)) }
                mainClock.autoAdvance = false
                setContent { ChessTierApp(facade, initialStack = leg.stack, introEnabled = false, night = night) }
                mainClock.advanceTimeBy(300)
                Thread.sleep(500)
                mainClock.advanceTimeBy(300)
                try {
                    Driver(this, rec, opponent, facade).(leg.body)()
                } catch (_: LegAborted) {
                    aborted = true
                }
            }
        } catch (error: Throwable) {
            // After a recorded crash the harness may rethrow the same failure while closing; an unrecorded one is real.
            if (!aborted) throw error
        } finally {
            runCatching { runBlocking { facade.shutdown() } }
        }
    }

    private fun png(test: SkikoComposeUiTest): ByteArray {
        val out = ByteArrayOutputStream()
        // With a dialog open there are two roots; the last one is the dialog layer, drawn over the screen.
        ImageIO.write(test.onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", out)
        return out.toByteArray()
    }

    // --- The route ----------------------------------------------------------------------------------------

    private fun legs() = listOf(
        LegDef(BackStack(), script = listOf("f7f6", "g7g5"), startGame = false, body = { navigationAndChallenge() }),
        LegDef(MatchStack, script = listOf("e7e5"), startGame = true, body = { newGame(white = true) }),
        LegDef(MatchStack, script = listOf("e7e5"), startGame = true, body = { newGame(white = false) }),
        LegDef(MatchStack, script = listOf("e7e5", "d8h4"), startGame = true, body = { lossAndReview() }),
    )

    private fun Driver.navigationAndChallenge() {
        step("home", "Início") { await("Continuar treino") }
        step("map", "Mapa") { tap("MAPA"); await("Treinar") }
        step("trainings", "Treinos") { tap("TREINOS") }
        step("badges", "Insígnias") { tap("INSÍGNIAS") }
        step("map-again", "Mapa, de volta") { tap("MAPA"); await("Treinar") }
        step("intro-from-train", "Mapa: Treinar abre a apresentação") { tap("Treinar") }
        step("training", "Treino") { tap("Pular"); tap("Treinar primeiro"); await("Desafio valendo a insígnia") }
        step("lesson", "Lição: primeira posição") { tap(if (has("Começar")) "Começar" else "Continuar") }
        step("lesson-solved", "Lição: posição resolvida") { solveFirstSarahPosition() }
        step("training-again", "Lição: voltar ao treino") { tapDescription("Voltar"); await("Desafio valendo a insígnia") }
        step("map-after-training", "Treino: voltar ao mapa") { tapDescription("Voltar"); await("Treinar") }
        // Shortcut: the remaining lessons are finished through the facade so Desafiar opens on the map.
        step("map-challenge-open", "Mapa: desafio liberado") { unlockChallenge(); await("Desafiar") }
        step("intro-from-challenge","Mapa: Desafiar abre a apresentação") { tap("Desafiar") }
        step("intro-skipped", "Apresentação: pular") { tap("Pular") }
        step("match-start", "Partida: início") { tap(if (has("Revanche")) "Revanche" else "Desafiar"); await("qualquer lance", substring = true) }
        // The match screen opens without a running game: the player starts one from the menu.
        step("match-new-game", "Partida: Nova de brancas") { openMenu(); tap("Nova de brancas"); awaitMyTurn() }
        step("match-move-1", "Partida: 1.e4") { move("e2", "e4"); awaitMyTurn() }
        step("match-move-2", "Partida: 2.d4") { move("d2", "d4"); awaitMyTurn() }
        step("menu-open", "Menu ⋯: aba Partida") { openMenu() }
        step("menu-tab-coach", "Menu ⋯: aba Coach") { tap("Coach") }
        step("menu-tab-visual", "Menu ⋯: aba Visual") { tap("Visual") }
        step("menu-tab-game", "Menu ⋯: de volta à aba Partida") { tap("Partida") }
        step("menu-hint", "Menu ⋯: Pedir dica") { tap("Pedir dica") }
        step("menu-takeback", "Menu ⋯: Voltar lance") { openMenu(); tap("Voltar lance") }
        step("menu-coach-lines", "Menu ⋯: Falas do coach") { openMenu(); tap("Coach"); tap("Falas do coach"); await("Fechar") }
        step("menu-coach-lines-closed", "Falas do coach: fechar") { tap("Fechar") }
        step("menu-lessons", "Menu ⋯: Aulas") { openMenu(); tap("Aulas") }
        step("menu-lessons-back", "Aulas: voltar à partida") { tapDescription("Voltar"); awaitMyTurn() }
        step("match-replay-move-2", "Partida: 2.d4 de novo") { opponent.script.addFirst("g7g5"); move("d2", "d4"); awaitMyTurn() }
        step("match-mate", "Partida: 3.Dh5 mate") { move("d1", "h5") }
        step("badge", "Insígnia conquistada") { await("Insígnia da Pata") }
        step("badge-continue", "Insígnia: seguir") { tap("Seguir para o Píer"); await("Treinar") }
    }

    private fun Driver.unlockChallenge() {
        val sarah = Roster.all.first()
        runBlocking {
            var guard = 0
            while (facade.journey.value.floor(sarah.floor) !is FloorProgress.ChallengeOpen && guard++ < 60) {
                facade.completeLessonPosition(sarah.id)
            }
        }
        settle()
    }

    private fun Driver.solveFirstSarahPosition() {
        val lesson = LessonCatalog.forOpponent(Roster.all.first().id)!!.first()
        val position = LessonBank.positionsFor(lesson)!!.first()
        val answer = position.answers.first()
        val blackToMove = ChessGame.fromFen(position.fen).sideToMove != 'w'
        move(answer.from, answer.to, flip = blackToMove)
        await("Isso mesmo!")
    }

    private fun Driver.newGame(white: Boolean) {
        val label = if (white) "Nova de brancas" else "Nova de pretas"
        val slug = if (white) "white" else "black"
        step("match-start-$slug", "Partida: início") { awaitMyTurn() }
        step("match-move-$slug", "Partida: 1.e4") { move("e2", "e4"); awaitMyTurn() }
        step("menu-open-$slug", "Menu ⋯ antes de $label") { openMenu() }
        step("menu-new-$slug", "Menu ⋯: $label") { tap(label); awaitMyTurn() }
    }

    private fun Driver.lossAndReview() {
        step("match-start", "Partida: início") { awaitMyTurn() }
        step("match-loss-1", "Partida: 1.f3") { move("f2", "f3"); awaitMyTurn() }
        step("match-loss-2", "Partida: 2.g4, mate das pretas") { move("g2", "g4"); await("PARTIDA ENCERRADA") }
        step("review-open", "Fim: Rever") { tap("Rever com", substring = true) }
        step("review-next", "Revisão: Próximo") { tap("Próximo") }
        step("review-close", "Revisão: Fechar") { tap("Fechar") }
        step("game-over-new-white", "Fim: Nova de brancas") { tap("Nova de brancas"); awaitMyTurn() }
    }
}

