package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.replayMoves
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.ProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.insight.Concept
import app.chesstier.puzzle.GamePuzzle
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/** Black blunders with 3...Nf6: White to move has Qxf7#, the only winning move. */
private val scholarMoves = listOf("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6")
private val scholarFen = replayMoves(scholarMoves, ChessGame.STARTING_FEN)!!.game.fen()
private fun key(fen: String) = fen.split(' ').take(4)

/** Sees mate in one at the Scholar's-mate position (best line far ahead of the runner-up); elsewhere one dull line. */
private class MateSpotter : AnalysisEngine {
    override val name = "spotter"
    override suspend fun stop() {}
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val moves = ChessGame.fromFen(fen).legalMoves().map { it.uci() }
        val lines = if (key(fen) == key(scholarFen)) {
            listOf(Line(Eval(mate = 1), listOf("h5f7")), Line(Eval(cp = 0), listOf("d2d3")))
        } else {
            listOf(Line(Eval(cp = 0), listOf(moves.first())))
        }
        return PositionAnalysis(fen, lines, 10)
    }
}

/** Saves at once but answers late, like a loaded runner: the "missed" event comes out after the save has already happened. */
private class LateAnswerProgress(
    private val inner: InMemoryProgressRepository = InMemoryProgressRepository(),
) : ProgressRepository by inner {
    override suspend fun recordGamePuzzle(puzzle: GamePuzzle): Boolean = inner.recordGamePuzzle(puzzle).also { delay(500) }
}

private class PuzzleGameReplies(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

private fun forkPuzzle(id: String) = Puzzle(id, scholarFen, listOf("h5f7"), 1000, setOf(Concept.FORK))
private fun matePuzzle(id: String) = Puzzle(id, scholarFen, listOf("h5f7"), 1000, setOf(Concept.CHECKMATE))

/** The game's tactics reach the progress and the events (#65), through the facade the way the app drives it. */
class GamePuzzleFacadeTest {
    private val events = mutableListOf<PuzzleEvent>()
    private val scope = CoroutineScope(Dispatchers.Default)

    private fun facade(progress: ProgressRepository, bank: PuzzleBank = PuzzleBank(emptyList())): TrainingFacade {
        val facade = TrainingFacade(
            board = MockChessnutBoard(),
            engine = PuzzleGameReplies("e7e5", "b8c6", "g8f6"),
            progress = progress,
            analyst = MateSpotter(),
            random = Random(1),
            puzzleBank = bank,
            decisionTimeoutMs = 200,
        )
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            facade.puzzleEvents.collect { synchronized(events) { events += it } }
        }
        return facade
    }

    /** Plays the moves in the background: a blunder opens a teaching moment that holds simulateUci until answered. */
    private fun playUntilTheFourthMove(facade: TrainingFacade, fourth: String) {
        scope.launch {
            facade.startGame(PlayerColor.WHITE)
            for (uci in listOf("e2e4", "d1h5", "f1c4", fourth)) facade.simulateUci(uci)
        }
    }

    private suspend fun awaitUntil(what: String, condition: suspend () -> Boolean) {
        try {
            withContext(Dispatchers.Default) { withTimeout(30_000) { while (!condition()) delay(20) } }
        } catch (_: TimeoutCancellationException) {
            fail("Did not happen in 30 s: $what; events=$events")
        }
    }

    private fun seen(): List<PuzzleEvent> = synchronized(events) { events.toList() }

    @Test
    fun aMissedTacticIsSavedWithTheRightPosition() = runTest {
        val progress = InMemoryProgressRepository()
        playUntilTheFourthMove(facade(progress), fourth = "d2d3")
        awaitUntil("missed event") { seen().any { it is PuzzleEvent.Missed } } // emitted after the save, so wait for it

        assertEquals(listOf(GamePuzzle(scholarFen, "h5f7", Concept.CHECKMATE, found = false)), progress.gamePuzzles())
        assertEquals(listOf<PuzzleEvent>(PuzzleEvent.Missed(Concept.CHECKMATE)), seen())
        scope.cancel()
    }

    @Test
    fun theMissedEventArrivesEvenWhenTheSaveAnswersLate() = runTest {
        val progress = LateAnswerProgress()
        playUntilTheFourthMove(facade(progress), fourth = "d2d3")
        awaitUntil("missed event") { seen().any { it is PuzzleEvent.Missed } } // emitted after the save, so wait for it

        assertEquals(listOf<PuzzleEvent>(PuzzleEvent.Missed(Concept.CHECKMATE)), seen())
        scope.cancel()
    }

    @Test
    fun aFoundTacticGivesTheSealOnlyTheFirstTime() = runTest {
        val progress = InMemoryProgressRepository()
        playUntilTheFourthMove(facade(progress), fourth = "h5f7")
        awaitUntil("found event") { seen().any { it is PuzzleEvent.Found } }
        assertEquals(listOf<PuzzleEvent>(PuzzleEvent.Found(Concept.CHECKMATE, firstTime = true)), seen())

        // Another game with the same repository: the same tactic again is still saved once and gives no new seal.
        synchronized(events) { events.clear() }
        playUntilTheFourthMove(facade(progress), fourth = "h5f7")
        awaitUntil("second game found event") { seen().any { it is PuzzleEvent.Found } }
        assertEquals(listOf<PuzzleEvent>(PuzzleEvent.Found(Concept.CHECKMATE, firstTime = false)), seen())
        assertEquals(1, progress.gamePuzzles().size)
        scope.cancel()
    }

    @Test
    fun unlockingAThemeReleasesItsBankPuzzles() = runTest {
        val progress = InMemoryProgressRepository()
        val bank = PuzzleBank(listOf(matePuzzle("m1"), matePuzzle("m2"), forkPuzzle("f1")))
        playUntilTheFourthMove(facade(progress, bank), fourth = "h5f7")
        awaitUntil("theme unlocked") { seen().any { it is PuzzleEvent.ThemeUnlocked } }

        assertEquals(PuzzleEvent.ThemeUnlocked(Concept.CHECKMATE, bankCount = 2), seen().filterIsInstance<PuzzleEvent.ThemeUnlocked>().single())
        scope.cancel()
    }
}
