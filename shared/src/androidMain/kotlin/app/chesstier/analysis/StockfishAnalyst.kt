package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.engine.EnginePack
import app.chesstier.engine.STOCKFISH_NET_KEYS
import app.chesstier.engine.Lc0Runtime
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

private const val ENGINE_TAG = "ChessTier/Engine"

actual fun platformAnalysisEngine(): AnalysisEngine? =
    Lc0Runtime.context?.let { context ->
        // O analista pede as redes ao mesmo EngineNets do adversário (#842): mesma opção de Wi-Fi, um download por vez.
        NetBackedAnalysisEngine(
            delegate = StockfishAnalyst(context),
            nets = Lc0Runtime.nets,
            keys = { if (EnginePack.isLeanStockfish(context)) STOCKFISH_NET_KEYS else emptyList() },
            scope = Lc0Runtime.scope,
        )
    }

/**
 * Stockfish num processo só para análise, separado do oponente (que pode ser a Maia).
 * Configurado leve para o celular: 1 thread, hash pequeno, MultiPV e tempo curto por posição.
 */
class StockfishAnalyst(private val context: android.content.Context) : AnalysisEngine {
    override val name = "Stockfish (análise)"
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var multiPvSet = 0

    override suspend fun stop() {
        withContext(Dispatchers.IO) {
            runCatching { send("quit") }
            process?.destroy()
            process?.waitFor(2, TimeUnit.SECONDS)
            process = null
            writer = null
            reader = null
            multiPvSet = 0
        }
    }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis =
        withContext(Dispatchers.IO) {
            ensureStarted()
            if (multiPvSet != multiPv) {
                send("setoption name MultiPV value $multiPv")
                send("isready"); waitFor("readyok")
                multiPvSet = multiPv
            }
            val side = Side.ofSideToMove(ChessGame.fromFen(fen).sideToMove)
            send("position fen $fen")
            send("go movetime $movetimeMs")
            val infos = mutableListOf<UciInfo>()
            while (true) {
                val line = reader?.readLine() ?: error("O Stockfish de análise encerrou.")
                if (line.startsWith("bestmove")) break
                UciInfoParser.parse(line, side)?.let { infos += it }
            }
            UciInfoParser.collect(fen, infos).also { pa ->
                logInfo("Análise d=${pa.depth} ${pa.lines.joinToString(" | ") { "${it.eval} ${it.pvUci.take(3).joinToString(" ")}" }}")
            }
        }

    private fun ensureStarted() {
        if (process?.isAlive == true) return
        val binary = EnginePack(context) {}.ensureStockfish()
        logInfo("Analista: ${binary.absolutePath}")
        val proc = try {
            ProcessBuilder(listOf(binary.absolutePath)).directory(context.filesDir).redirectErrorStream(true).start()
        } catch (error: Exception) {
            logError("Analista não executou", error)
            throw error
        }
        process = proc
        writer = OutputStreamWriter(proc.outputStream)
        reader = BufferedReader(InputStreamReader(proc.inputStream))
        send("uci"); waitFor("uciok")
        val netOptions = try {
            EnginePack(context) {}.stockfishNetOptions()
        } catch (error: Exception) {
            logError("analista sem rede: ${error.message}", error, ENGINE_TAG)
            throw error
        }
        netOptions.forEach(::send)
        send("setoption name Threads value 1")
        send("setoption name Hash value 16")
        send("isready"); waitFor("readyok")
        multiPvSet = 0
        logInfo("analista pronto redes=${netOptions.size}", ENGINE_TAG)
    }

    private fun send(cmd: String) {
        val out = writer ?: return
        out.write("$cmd\n")
        out.flush()
    }

    private fun waitFor(token: String) {
        while (true) {
            val line = reader?.readLine() ?: error("O Stockfish de análise encerrou antes de '$token'.")
            if (line.contains(token)) return
        }
    }
}
