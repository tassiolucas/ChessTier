package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.journey.Roster
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlin.test.Test

/**
 * Measurement tool (not a regression test): plays quick matches between each floor's opponent
 * configuration and a Stockfish reference (UCI_LimitStrength/UCI_Elo, floor 1320), then estimates Elo.
 * Skipped unless ELO_CALIBRATION=1. Env: STOCKFISH_PATH, ELO_FLOORS (default "1,2"), ELO_GAMES (40),
 * ELO_MOVETIME_MS (50, both sides), ELO_THREADS (8), ELO_OUT (docs file to write), ELO_SEED.
 * Run: docs/ELO_CALIBRATION.md.
 */
class EloCalibrationTool {
    private data class Tally(var w: Int = 0, var d: Int = 0, var l: Int = 0)

    @Test
    fun measure() {
        if (System.getenv("ELO_CALIBRATION") != "1") return
        val floors = (System.getenv("ELO_FLOORS") ?: "1,2").split(',').map { it.trim().toInt() }
        val games = (System.getenv("ELO_GAMES") ?: "40").toInt()
        val moveMs = (System.getenv("ELO_MOVETIME_MS") ?: "50").toLong()
        val threads = (System.getenv("ELO_THREADS") ?: "8").toInt()
        val seed = (System.getenv("ELO_SEED") ?: "179").toInt()
        val pool = Executors.newFixedThreadPool(threads)
        val rows = StringBuilder()
        for (floor in floors) {
            val opp = requireNotNull(Roster.forFloor(floor))
            var subject = opponentSettings(opp.challengeEngineElo).copy(movetimeMs = moveMs)
            // Sweep overrides: ELO_SKILL, ELO_RATE replace the floor's own configuration.
            System.getenv("ELO_SKILL")?.let { subject = subject.copy(skillLevel = it.toInt()) }
            System.getenv("ELO_RATE")?.let { subject = subject.copy(randomMoveRate = it.toDouble()) }
            // Reference: Stockfish UCI_Elo; below 1320 optionally a rung already measured (ELO_REF_*).
            val refRate = System.getenv("ELO_REF_RATE")?.toDouble() ?: 0.0
            val anchor = System.getenv("ELO_REF_ELO")?.toInt()
                ?: opp.challengeEngineElo.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX)
            val reference = EngineSettings(
                kind = EngineKind.STOCKFISH, elo = if (refRate > 0) 1000 else anchor, skillLevel =
                System.getenv("ELO_REF_SKILL")?.toInt() ?: 20, movetimeMs = moveMs, randomMoveRate = refRate,
            )
            val tally = Tally()
            val jobs = (0 until games).map { g ->
                pool.submit(Callable { playGame(subject, reference, subjectWhite = g % 2 == 0, Random(seed + floor * 1000 + g)) })
            }
            jobs.forEach { j ->
                when (j.get()) { 1.0 -> tally.w++; 0.5 -> tally.d++; else -> tally.l++ }
            }
            val e = estimateElo(anchor, tally.w, tally.d, tally.l)
            val row = "| $floor | ${opp.name} | ${opp.eloMin}–${opp.eloMax} | ${describe(subject)} r=${subject.randomMoveRate} | $anchor | " +
                "${tally.w}/${tally.d}/${tally.l} | ${e.mid} (${e.low}–${e.high}) | ${verdict(e, opp.eloMin, opp.eloMax)} |"
            println("ELO_ROW $row")
            rows.appendLine(row)
        }
        pool.shutdown()
        System.getenv("ELO_OUT")?.let { File(it).appendText(rows.toString()) }
    }

    private fun describe(s: EngineSettings) =
        if (s.elo < STOCKFISH_ELO_MIN) "skill ${s.skillLevel}" else "UCI_Elo ${s.elo}"

    private fun verdict(e: EloInterval, min: Int, max: Int) = when {
        e.low > max -> "forte demais"
        e.high < min -> "fraco demais"
        else -> "na faixa"
    }

    /** Returns the subject's score: 1, 0.5 or 0. */
    private fun playGame(subject: EngineSettings, reference: EngineSettings, subjectWhite: Boolean, rnd: Random): Double {
        val a = WeakeningEngine(NativeChessEngine(), rnd)
        val b = WeakeningEngine(NativeChessEngine(), rnd)
        return runBlocking {
            a.start(subject); b.start(reference)
            try {
                val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
                repeat(2) { game.legalMoves().takeIf { it.isNotEmpty() }?.let { m -> game.applyMove(m[rnd.nextInt(m.size)]) } }
                var ply = 0
                while (ply < MAX_PLIES && game.legalMoves().isNotEmpty() && !game.isDrawByRule()) {
                    val whiteToMove = game.sideToMove == 'w'
                    val engine = if (whiteToMove == subjectWhite) a else b
                    game.applyMove(engine.bestMove(game))
                    ply++
                }
                when {
                    game.isCheckmate() -> if ((game.sideToMove == 'w') == subjectWhite) 0.0 else 1.0
                    else -> 0.5
                }
            } finally {
                a.stop(); b.stop()
            }
        }
    }

    private companion object { const val MAX_PLIES = 200 }
}
