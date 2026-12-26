package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.engine.EngineNetMissingException
import app.chesstier.engine.EnginePack
import app.chesstier.engine.STOCKFISH_NET_KEYS
import app.chesstier.engine.Lc0Runtime
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

private const val ENGINE_TAG = "ChessTier/Engine"

actual fun platformAnalysisEngine(): AnalysisEngine? =
    Lc0Runtime.context?.let { context ->
        // O analista pede as redes ao mesmo EngineNets do adversário (#842): mesma opção de Wi-Fi, um download por vez.
        NetBackedAnalysisEngine(
            // Limite de tempo para iniciar e para cada posição; estourando, o processo morre e a fila segue (#1020).
            delegate = GuardedAnalyst(StockfishAnalyst(context), Lc0Runtime.scope, Dispatchers.IO),
            nets = Lc0Runtime.nets,
            keys = { if (EnginePack.isLeanStockfish(context)) STOCKFISH_NET_KEYS else emptyList() },
            scope = Lc0Runtime.scope,
        )
    }

/**
 * Stockfish num processo só para análise, separado do oponente (que pode ser a Maia).
 * Configurado leve para o celular: 1 thread, hash pequeno, MultiPV e tempo curto por posição.
 * Os limites de tempo ficam no [GuardedAnalyst]: aqui as leituras bloqueiam, e [stop] é o que as solta.
 */
class StockfishAnalyst(private val context: android.content.Context) : UciAnalystProcess {
    override val name = "Stockfish (análise)"

    /** O processo e seus fluxos num objeto só: uma thread presa de um processo morto nunca lê os fluxos do novo. */
    private class Session(val process: Process) {
        val writer = OutputStreamWriter(process.outputStream)
        val reader = BufferedReader(InputStreamReader(process.inputStream))
        var multiPvSet = 0

        fun send(cmd: String) {
            writer.write("$cmd\n")
            writer.flush()
        }

        fun waitFor(token: String) {
            while (true) {
                val line = reader.readLine() ?: error("O Stockfish de análise encerrou antes de '$token'.")
                if (line.contains(token)) return
            }
        }
    }

    private val lock = Any()
    @Volatile private var session: Session? = null

    /** Sobe a cada [stop]: um [start] que estava no meio (estourou o limite) não deixa um processo órfão para trás. */
    private var epoch = 0

    override val isRunning: Boolean get() = session?.process?.isAlive == true

    override suspend fun stop() {
        withContext(Dispatchers.IO) {
            val old = synchronized(lock) { epoch++; session.also { session = null } } ?: return@withContext
            // Sem "quit" nem flush: num processo congelado com o pipe cheio eles bloqueiam sem limite. Morte garantida e limitada.
            if (!killAndroidProcess(old.process)) logInfo("analista: o processo não morreu em tempo", ENGINE_TAG)
        }
    }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis =
        withContext(Dispatchers.IO) {
            val s = session ?: error("O Stockfish de análise não está rodando.")
            if (s.multiPvSet != multiPv) {
                s.send("setoption name MultiPV value $multiPv")
                s.send("isready"); s.waitFor("readyok")
                s.multiPvSet = multiPv
            }
            val side = Side.ofSideToMove(ChessGame.fromFen(fen).sideToMove)
            s.send("position fen $fen")
            s.send("go movetime $movetimeMs")
            val infos = mutableListOf<UciInfo>()
            while (true) {
                val line = s.reader.readLine() ?: error("O Stockfish de análise encerrou.")
                if (line.startsWith("bestmove")) break
                UciInfoParser.parse(line, side)?.let { infos += it }
            }
            UciInfoParser.collect(fen, infos).also { pa ->
                logInfo("Análise d=${pa.depth} ${pa.lines.joinToString(" | ") { "${it.eval} ${it.pvUci.take(3).joinToString(" ")}" }}")
            }
        }

    override suspend fun start() {
        withContext(Dispatchers.IO) {
            if (isRunning) return@withContext
            val startEpoch = synchronized(lock) { epoch }
            val binary = EnginePack(context) {}.ensureStockfish()
            logInfo("Analista: ${binary.absolutePath}")
            val proc = try {
                ProcessBuilder(listOf(binary.absolutePath)).directory(context.filesDir).redirectErrorStream(true).start()
            } catch (error: Exception) {
                logError("Analista não executou", error)
                throw error
            }
            val s = Session(proc)
            synchronized(lock) {
                if (epoch != startEpoch) { killAndroidProcess(proc); throw CancellationException("o analista foi parado durante o início") }
                session = s
            }
            try {
                s.send("uci"); s.waitFor("uciok")
                val netOptions = try {
                    EnginePack(context) {}.stockfishNetOptions()
                } catch (error: EngineNetMissingException) {
                    // Rede recém-descartada (#1016): a fila baixa de novo e tenta outra vez; não é erro do app, sem stack trace.
                    logInfo("analista sem rede: ${error.message}", ENGINE_TAG)
                    throw error
                }
                netOptions.forEach(s::send)
                s.send("setoption name Threads value 1")
                s.send("setoption name Hash value 16")
                s.send("isready"); s.waitFor("readyok")
                s.multiPvSet = 0
                logInfo("analista pronto redes=${netOptions.size}", ENGINE_TAG)
            } catch (e: Throwable) {
                // Início pela metade: o processo vivo sem as redes responderia a análise errada na próxima vez.
                synchronized(lock) { if (session === s) session = null }
                killAndroidProcess(proc)
                throw e
            }
        }
    }
}
