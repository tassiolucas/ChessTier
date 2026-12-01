package app.chesstier.academy.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import app.chesstier.lessons.firststeps.CaptureOutcome
import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.StarRun
import app.chesstier.training.pack.TrainingCards
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.CardExit
import app.chesstier.training.session.RunPhase
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalBoardProbe
import app.chesstier.ui.boardRect
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * AC-TRE-13 (#519): the board never changes place or size between the states of one screen. The header and the instruction keep their
 * room while the board moves (hidden, not removed), and lição 1 sizes the board for its tallest speech.
 * Each test lists every state of a screen, measures the board in the root, and wants one single rectangle.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StableBoardLayoutScreenshotTest {
    private val pack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    private val answers = TrainingCards.of(pack).associate { it.fen to it.answerSan }
    private val ctx = TrainingContext("Italiana", "", true, null, null, null, null)
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private val noBoard = BoardInteraction({ false }, { emptySet() }, { _, _ -> })
    private val line: List<Pair<String, String>> = run {
        val g = ChessGame.fromFen(ChessGame.STARTING_FEN)
        pack.lines.first().moves.mapNotNull { m ->
            val mv = checkNotNull(g.parseMove(m.san)); g.applyMove(mv)
            (mv.from to mv.to).takeIf { m.why != null }
        }
    }

    /** A card slides in from the pile (#489): once it has landed it is at rest. */
    private val AT_REST = listOf(0L, 1000L, 1500L)

    private fun flow() = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
    private fun TrainingFlow.rest() { while (settling != null) settled() }
    private fun TrainingFlow.answer() {
        val m = checkNotNull(ChessGame.fromFen(fen).parseMove(answers.getValue(fen))); play(m.from, m.to)
    }

    /** Where the board is, in the root, at each of the [times] (ms) of the screen drawn by [content]. */
    private fun boardAt(times: List<Long> = listOf(0, 300, 900, 1500), restOnly: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit): Set<Rect> {
        val seen = mutableSetOf<Rect>()
        val boards = mutableSetOf<LayoutCoordinates>()
        // The screen's own delay()s (hold of each settle frame) run on this virtual clock, moved only together with the frames below:
        // on the real clock a slow runner let the card start leaving before the shot, a race (AC-TRE-13, #519).
        val clock = TestCoroutineScheduler()
        val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = StandardTestDispatcher(clock)) {
            ChessTierTheme(night = false) {
                PaperBackground { CompositionLocalProvider(LocalBoardProbe provides { boards += it }) { content() } }
            }
        }
        // Read where each board is AFTER each frame, not when it laid out: a card sliding in moves by graphicsLayer, with no new layout (#570).
        var now = 0L
        times.forEachIndexed { i, t ->
            if (restOnly && i == times.lastIndex) seen.clear()
            clock.advanceTimeBy(t - now); clock.runCurrent(); now = t
            scene.render(t * 1_000_000L)
            boards.removeAll { !it.isAttached }
            boards.forEach { seen += it.boardRect() }
        }
        scene.close()
        return seen
    }

    private fun training(v: TrainingView, times: List<Long> = listOf(0, 300, 900, 1500), restOnly: Boolean = false) = boardAt(times, restOnly) { TrainingScreen(v, ctx, noBoard, actions) }

    private fun assertOneBoard(states: Map<String, Set<Rect>>) {
        val all = states.values.flatten().toSet()
        assertTrue(states.values.all { it.isNotEmpty() }, "a state drew no board: ${states.filterValues { it.isEmpty() }.keys}")
        assertEquals(1, all.size, "the board moved between states: " + states.entries.joinToString { "${it.key}=${it.value}" })
    }

    // ---- Treino: every state of a phase ----

    private fun phaseStates(phase: RunPhase): Map<String, Set<Rect>> {
        val f = flow().also { it.start() }
        if (phase == RunPhase.ALONE) line.forEach { f.play(it.first, it.second); f.rest() }
        val states = linkedMapOf<String, Set<Rect>>()
        var i = 0
        while (true) {
            val run = f.view() as? TrainingView.Run ?: break
            if (run.phase != phase) break
            states["$phase $i run"] = training(run)
            val m = line[i]
            if (phase == RunPhase.ALONE) {
                val wrong = ChessGame.fromFen(f.fen).legalMoves().first { it.from != m.first || it.to != m.second }
                f.play(wrong.from, wrong.to)
                states["$phase $i mistake"] = training(f.view())
                f.tryAgain()
                f.askForHelp()
                states["$phase $i help"] = training(f.view())
            }
            f.play(m.first, m.second)
            states["$phase $i settling"] = training(assertIs<TrainingView.Settling>(f.view()))
            f.rest(); i++
        }
        return states
    }

    @Test fun guidedPhaseKeepsTheBoardStill() = assertOneBoard(phaseStates(RunPhase.GUIDED))

    @Test fun alonePhaseKeepsTheBoardStillInEveryState() = assertOneBoard(phaseStates(RunPhase.ALONE))

    // ---- Treino: the monte (cards) ----

    private fun onPile(): TrainingFlow {
        val f = flow().also { it.start() }
        var guard = 0
        while (f.view() !is TrainingView.Card && guard++ < 200) {
            val run = f.view()
            if (run is TrainingView.Hardest || (run is TrainingView.Run && run.phase == RunPhase.GUIDED) || run is TrainingView.Run) f.answer() else break
            f.rest()
        }
        assertIs<TrainingView.Card>(f.view())
        return f
    }

    @Test fun solvedCardKeepsTheBoardStill() {
        val front = onPile()
        val states = linkedMapOf("front" to training(front.view(), AT_REST, restOnly = true))
        front.answer()
        val s = assertIs<TrainingView.Settling>(front.view())
        assertEquals(CardExit.SOLVED, s.settle.exit)
        states["leaving"] = training(s, listOf(0, 100, 200))
        assertOneBoard(states)
    }

    @Test fun cardBackAndMissedCardKeepTheBoardStill() {
        val f = onPile()
        val states = linkedMapOf("front" to training(f.view(), AT_REST, restOnly = true))
        f.askForHelp()
        states["back"] = training(f.view(), AT_REST, restOnly = true)
        f.answer()
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(CardExit.SENT_BACK, s.settle.exit)
        states["sent back"] = training(s, listOf(0, 100, 200))
        assertOneBoard(states)
    }

    // ---- lição 1 ----

    private fun aula1(flow: FirstStepsFlow) = boardAt(listOf(0, 16)) { FirstStepsContent(flow, {}, {}, {}) }

    @Test fun aula1SetupKeepsTheBoardStillStepByStep() =
        assertOneBoard((0..5).associate { "placed $it" to aula1(FirstStepsFlow(stage = FirstStepsStage.START_POSITION, placed = it)) })

    @Test fun aula1CaptureKeepsTheBoardStillWithHintsAndAnswers() {
        val states = linkedMapOf<String, Set<Rect>>()
        for (hints in 0..2) for (outcome in listOf(CaptureOutcome.NONE, CaptureOutcome.RIGHT, CaptureOutcome.WRONG))
            states["hints $hints $outcome"] = aula1(FirstStepsFlow(stage = FirstStepsStage.CAPTURE, hints = hints, outcome = outcome))
        assertOneBoard(states)
    }

    @Test fun aula1PieceAndChallengeKeepTheBoardStill() {
        FirstPiece.entries.forEach { piece ->
            val states = linkedMapOf<String, Set<Rect>>()
            val demo = StarRun.demo(piece)
            assertOneBoard(mapOf("$piece demo" to aula1(FirstStepsFlow(stage = FirstStepsStage.PIECE, pieceIndex = piece.ordinal, run = demo))))
            val challenge = StarRun.challenge(piece)
            states["$piece challenge"] = aula1(FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, pieceIndex = piece.ordinal, run = challenge))
            states["$piece challenge hint"] = aula1(FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, pieceIndex = piece.ordinal, run = challenge, challengeHint = true))
            assertOneBoard(states)
        }
    }
}
