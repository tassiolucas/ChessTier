package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.engine.WeakeningEngine
import app.chesstier.engine.opponentFor
import app.chesstier.journey.Roster
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Locks the engine configuration chosen from the Elo measurement (docs/ELO_CALIBRATION.md, #179).
 * Rates come from the match ladder vs Stockfish UCI_Elo 1320 (skill 0 alone ~1360; rate 0.1 ~900,
 * 0.2 ~650, 0.5 ~260).
 */
class FloorStrengthConfigTest {
    private fun spec(floor: Int) = opponentFor(Roster.forFloor(floor)!!.challengeEngineElo)

    @Test
    fun sarahPlaysSkillZeroWithAboutHalfRandomMoves() {
        val s = spec(1)
        assertEquals(0, s.skillLevel)
        assertTrue(s.randomMoveRate in 0.40..0.50, "rate=${s.randomMoveRate}")
    }

    @Test
    fun raffiBlundersLessThanSarah() {
        val r = spec(2)
        assertEquals(0, r.skillLevel)
        assertTrue(r.randomMoveRate in 0.12..0.18, "rate=${r.randomMoveRate}")
    }

    @Test
    fun carolBlundersLessThanRaffi() {
        val c = spec(3)
        assertEquals(0, c.skillLevel)
        assertTrue(c.randomMoveRate in 0.05..0.10, "rate=${c.randomMoveRate}")
    }

    @Test
    fun rateNeverGrowsWithElo() {
        val rates = (0..1099 step 50).map { opponentFor(it).randomMoveRate }
        assertTrue(rates.zipWithNext().all { (a, b) -> a >= b }, "rates=$rates")
    }

    @Test
    fun maiaAndStrongStockfishBandsAreUntouched() {
        listOf(1100, 1500, 1900, 2400, 3000).forEach { assertEquals(0.0, opponentFor(it).randomMoveRate) }
    }

    private class Fixed(val move: Move) : ChessEngine {
        var started: EngineSettings? = null
        override suspend fun start(settings: EngineSettings) { started = settings }
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame) = move
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(7, listOf("e2e4"))
    }

    @Test
    fun weakeningEngineKeepsTheEngineMoveAtRateZero() = runTest {
        val best = Move("e2", "e4")
        val e = WeakeningEngine(Fixed(best), Random(1))
        e.start(EngineSettings(randomMoveRate = 0.0))
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        repeat(20) { assertEquals(best, e.bestMove(game)) }
    }

    @Test
    fun weakeningEngineAlwaysPlaysLegalMovesAndDeviatesAtRateOne() = runTest {
        val best = Move("e2", "e4")
        val e = WeakeningEngine(Fixed(best), Random(2))
        e.start(EngineSettings(randomMoveRate = 1.0))
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val moves = (1..60).map { e.bestMove(game) }
        assertTrue(moves.all { game.isLegal(it) })
        assertTrue(moves.any { it != best })
    }

    @Test
    fun weakeningEngineLeavesAnalysisAtFullStrength() = runTest {
        val e = WeakeningEngine(Fixed(Move("e2", "e4")), Random(3))
        e.start(EngineSettings(randomMoveRate = 1.0))
        assertEquals(7, e.analyse(ChessGame.fromFen(ChessGame.STARTING_FEN), 10).scoreCp)
    }
}
