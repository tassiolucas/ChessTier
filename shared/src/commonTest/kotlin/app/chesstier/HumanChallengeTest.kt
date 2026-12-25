package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.coach.director.TeachMode
import app.chesstier.engine.WeakeningEngine
import app.chesstier.journey.Roster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

private class ChallengeScriptedEngine(val move: String) : ChessEngine {
    val started = mutableListOf<EngineSettings>()
    override suspend fun start(settings: EngineSettings) { started += settings }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        Move.fromUci(move)?.takeIf { game.isLegal(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** The player's first move is always a blunder for this analyst: the best move is e2e4 and everything else loses badly. */
private class BlunderingAnalyst : AnalysisEngine {
    override val name = "blunder"
    override suspend fun stop() {}
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val start = fen.startsWith(ChessGame.STARTING_PLACEMENT)
        val first = ChessGame.fromFen(fen).legalMoves().first().uci()
        return PositionAnalysis(fen, listOf(Line(Eval(cp = if (start) 0 else -900), listOf(if (start) "e2e4" else first))), 10)
    }
}

/**
 * #176. AC-PAR-06: the challenge opponent errs like a human. AC-PAR-07: strength stays in the floor band and
 * follows the player (facade level, seeded draws).
 */
class HumanChallengeTest {
    private fun human(engineMove: String, seed: Int, rate: Double = 1.0) = runTestEngine(WeakeningEngine(ChallengeScriptedEngine(engineMove), Random(seed)), rate)

    private fun runTestEngine(e: WeakeningEngine, rate: Double) = e to EngineSettings(randomMoveRate = rate, humanErrors = true)

    // AC-PAR-06: back-rank mate in 1 on a8, even when the engine move and the error draw both say otherwise.
    @Test
    fun acPar06NeverSkipsAMateInOneSheCanGive() = runTest {
        val game = ChessGame.fromFen("6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1")
        for (seed in 1..200) {
            val (e, s) = human("g1f1", seed)
            e.start(s)
            assertEquals("a1a8", e.bestMove(game).uci(), "seed $seed")
        }
    }

    // AC-PAR-06: black threatens Ra1#; Rd2 (the engine move here) allows it, so she must keep the first rank guarded.
    @Test
    fun acPar06AlwaysDefendsAMateInOneThreatWhenADefenceExists() = runTest {
        val game = ChessGame.fromFen("r5k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")
        for (seed in 1..300) {
            val (e, s) = human("d1d2", seed)
            e.start(s)
            val reply = e.bestMove(game)
            val after = game.copy().also { it.applyMove(reply) }
            val blackMates = after.legalMoves().any { m -> after.copy().let { it.applyMove(m) && it.isCheckmate() } }
            assertTrue(!blackMates, "seed $seed: ${reply.uci()} allows mate in 1")
        }
    }

    // AC-PAR-06: intentional errors are mostly non-catastrophic: far fewer queens left en prise than uniformly random moves.
    @Test
    fun acPar06IntentionalErrorsRarelyHangTheQueen() = runTest {
        val game = ChessGame.fromFen("4k3/8/8/2p5/3Q4/8/8/4K3 w - - 0 1")
        fun hangsQueen(m: Move): Boolean {
            val after = game.copy().also { it.applyMove(m) }
            return after.legalMoves().any { after.pieceAt(it.to)?.lowercaseChar() == 'q' }
        }
        val n = 600
        var humanHangs = 0
        var randomHangs = 0
        val rnd = Random(7)
        for (seed in 1..n) {
            val (e, s) = human("d4c5", seed)
            e.start(s)
            if (hangsQueen(e.bestMove(game))) humanHangs++
            if (hangsQueen(game.legalMoves().random(rnd))) randomHangs++
        }
        assertTrue(randomHangs > n * 0.15, "baseline too small: $randomHangs")
        assertTrue(humanHangs < n * 0.08, "human errors hang the queen $humanHangs/$n times")
    }

    // AC-PAR-06: a rate of 0 plays the engine move, with the mate guard only.
    @Test
    fun acPar06RateZeroKeepsTheEngineMove() = runTest {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val (e, s) = human("e2e4", 3, rate = 0.0)
        e.start(s)
        repeat(20) { assertEquals("e2e4", e.bestMove(game).uci()) }
    }

    // AC-PAR-07 (#176): floors 2 to 4 keep their bands.
    @Test
    fun acPar07FloorsTwoToFourBands() {
        assertEquals(listOf(400 to 800, 800 to 1000, 1000 to 1200), (2..4).map { Roster.forFloor(it)!!.let { o -> o.eloMin to o.eloMax } })
    }

    private suspend fun awaitUntil(what: String, condition: () -> Boolean) {
        try {
            withContext(Dispatchers.Default) { withTimeout(10_000) { while (!condition()) delay(20) } }
        } catch (_: TimeoutCancellationException) {
            fail("Did not happen: $what")
        }
    }

    // AC-PAR-07: applyAdaptiveStrength restarts the engine with the Elo the player's moves earned, inside the band, and marks it human.
    // Teaching is off (TeachMode.NEVER): a blunder would otherwise open the teaching moment and hold the engine reply forever.
    // The strength earned by move 1 is only applied before the engine's reply to the NEXT move, so we wait for the move-1
    // insight (adaptTo runs when it is published) and then keep playing, with a time limit on every wait.
    @Test
    fun acPar07AdaptiveStrengthRestartsTheEngineInsideTheBand() = runTest {
        val engine = ChallengeScriptedEngine("e7e5")
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = engine,
            progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(InMemoryKeyValueStore()),
            analyst = BlunderingAnalyst(),
        ).also { it.initialize() }
        withContext(Dispatchers.Default) {
            facade.setTeachMode(TeachMode.NEVER)
            facade.beginChallenge(1)
            facade.startMarkedGame("sarah")
            assertEquals(200, engine.started.last().elo)
            facade.simulateUci("a2a3")
            awaitUntil("insight of the player's first move") { facade.insights.value.any { it.ply == 1 } }
            var extra = 0
            while (engine.started.size < 2 && extra < 3) {
                extra++
                val next = ChessGame.fromFen(facade.fen.value ?: ChessGame.STARTING_FEN).legalMoves().first().uci()
                facade.simulateUci(next)
                awaitUntil("engine reply to move $next") { facade.moves.value.size % 2 == 0 }
            }
        }
        val sarah = Roster.forFloor(1)!!
        assertTrue(engine.started.size >= 2, "the engine was restarted with the earned strength: ${engine.started.map { it.elo }}")
        assertTrue(engine.started.all { it.humanErrors })
        assertTrue(engine.started.all { it.elo in sarah.eloMin..sarah.eloMax }, engine.started.map { it.elo }.toString())
        assertTrue(engine.started.last().elo < 200, engine.started.map { it.elo }.toString())
    }
}
