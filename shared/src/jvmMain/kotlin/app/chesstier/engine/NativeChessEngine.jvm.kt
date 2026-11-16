package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

/**
 * UCI local (Stockfish ou Lc0 com pesos Maia).
 * Variáveis de ambiente: STOCKFISH_PATH, LC0_PATH, MAIA_WEIGHTS_PATH
 */
actual class NativeChessEngine actual constructor() : ChessEngine {
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var settings = EngineSettings()

    actual override suspend fun start(settings: EngineSettings) {
        stop()
        this.settings = settings
        val cmd = when (settings.kind) {
            EngineKind.STOCKFISH -> listOf(System.getenv("STOCKFISH_PATH") ?: "stockfish")
            EngineKind.HUMAN_MAIA -> buildLc0Command()
        }
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        process = proc
        writer = OutputStreamWriter(proc.outputStream)
        reader = BufferedReader(InputStreamReader(proc.inputStream))
        send("uci")
        waitFor("uciok")
        applyOptions()
        send("isready")
        waitFor("readyok")
    }

    actual override suspend fun stop() {
        try {
            send("quit")
        } catch (_: Exception) {
        }
        process?.destroy()
        process?.waitFor(2, TimeUnit.SECONDS)
        process = null
        writer = null
        reader = null
    }

    actual override suspend fun bestMove(game: ChessGame): Move {
        send("position fen ${game.fen()}")
        val go = when {
            settings.kind == EngineKind.HUMAN_MAIA -> "go nodes 1"
            settings.depth != null -> "go depth ${settings.depth}"
            else -> "go movetime ${settings.movetimeMs}"
        }
        send(go)
        val line = waitForMoveLine()
        val uci = line.substringAfter("bestmove ").substringBefore(' ')
        return uciToMove(uci)
    }

    actual override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis {
        send("position fen ${game.fen()}")
        send("go depth $depth")
        var score: Int? = null
        var pv = emptyList<String>()
        while (true) {
            val line = readLine() ?: break
            if (line.startsWith("info") && line.contains(" score cp ")) {
                score = line.substringAfter(" score cp ").substringBefore(' ').toIntOrNull()
                if (line.contains(" pv ")) {
                    pv = line.substringAfter(" pv ").trim().split(' ')
                }
            }
            if (line.startsWith("bestmove")) break
        }
        return EngineAnalysis(score, pv)
    }

    private fun buildLc0Command(): List<String> {
        val lc0 = System.getenv("LC0_PATH") ?: "lc0"
        val weights = System.getenv("MAIA_WEIGHTS_PATH")
        return buildList {
            add(lc0)
            if (!weights.isNullOrBlank()) add("--weights=$weights")
        }
    }

    private fun applyOptions() {
        when (settings.kind) {
            EngineKind.STOCKFISH -> {
                // Same rule as Android: below the UCI_Elo floor only Skill Level weakens the engine
                // (UCI_LimitStrength would clamp it to 1320 and override Skill Level).
                if (settings.elo < STOCKFISH_ELO_MIN) {
                    send("setoption name Skill Level value ${settings.skillLevel.coerceIn(0, 20)}")
                } else {
                    send("setoption name UCI_LimitStrength value true")
                    send("setoption name UCI_Elo value ${settings.elo.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX)}")
                }
            }
            EngineKind.HUMAN_MAIA -> {}
        }
    }

    private fun send(cmd: String) {
        writer?.apply {
            write("$cmd\n")
            flush()
        }
    }

    private fun readLine(): String? = reader?.readLine()

    private fun waitFor(token: String) {
        while (true) {
            val line = readLine() ?: return
            if (line.contains(token)) return
        }
    }

    private fun waitForMoveLine(): String {
        while (true) {
            val line = readLine() ?: error("Motor encerrado")
            if (line.startsWith("bestmove")) return line
        }
    }

    private fun uciToMove(uci: String): Move {
        val promo = if (uci.length == 5) uci[4] else null
        return Move(uci.substring(0, 2), uci.substring(2, 4), promo)
    }
}
