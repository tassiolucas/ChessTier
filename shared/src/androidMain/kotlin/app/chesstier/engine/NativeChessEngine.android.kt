package app.chesstier.engine

import android.content.Context
import android.os.Build
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.analysis.killAndroidProcess
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import app.chesstier.assets.androidEngineNets
import app.chesstier.assets.maiaNetKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

object Lc0Runtime {
    var context: Context? = null

    /** Engine nets downloaded on demand (#509), shared by every engine instance so one download serves all. */
    val nets: EngineNets by lazy { androidEngineNets(context ?: error("Contexto Android ausente para as redes.")) }
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

/** Opponent engine: the Lc0/Stockfish process once its nets are on disk, the built-in [LightEngine] while they download (#509). */
actual class NativeChessEngine actual constructor() : ChessEngine by OnDemandNetEngine(
    real = ProcessChessEngine(),
    light = LightEngine(),
    nets = Lc0Runtime.nets,
    scope = Lc0Runtime.scope,
    keysFor = { EnginePack.netKeysFor(Lc0Runtime.context ?: error("Contexto Android ausente."), it) },
)

/**
 * Roda o Lc0 (com a rede Maia) ou o Stockfish embutidos no APK e fala UCI.
 * `go nodes 1` devolve o lance da rede, sem busca.
 */
internal class ProcessChessEngine : ChessEngine {
    private val context = Lc0Runtime.context ?: error("Contexto Android ausente para a Maia.")
    private var statusListener: (String) -> Unit = {}
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var loadedKey: String? = null
    private var activeSettings = EngineSettings()

    override fun setStatusListener(listener: (String) -> Unit) {
        statusListener = listener
    }

    override suspend fun start(settings: EngineSettings) = withContext(Dispatchers.IO) {
        activeSettings = settings
        val key = loadedName(settings)
        if (process?.isAlive == true && loadedKey == key) {
            statusListener("$key pronta.")
            return@withContext
        }
        stopProcess()
        val pack = EnginePack(context, statusListener)
        val command = when (settings.kind) {
            EngineKind.HUMAN_MAIA -> {
                val bin = maiaBinFor(settings.maiaRatingBin)
                                val binary = pack.ensureLc0()
                                val weights = pack.ensureMaia(bin)
                statusListener("Carregando a Maia $bin…")
                listOf(binary.absolutePath, "--weights=${weights.absolutePath}")
            }
            EngineKind.STOCKFISH -> {
                                val binary = pack.ensureStockfish()
                statusListener("Carregando o Stockfish…")
                listOf(binary.absolutePath)
            }
        }
        logInfo("Motor: ${command.joinToString(" ")}")
        val proc = try {
            ProcessBuilder(command)
                .directory(context.filesDir)
                .redirectErrorStream(true)
                .start()
        } catch (error: Exception) {
            logError("Motor não executou", error)
            throw IllegalStateException("Não foi possível executar o $key: ${error.message}", error)
        }
        process = proc
        writer = OutputStreamWriter(proc.outputStream)
        reader = BufferedReader(InputStreamReader(proc.inputStream))
        try {
            send("uci")
            waitFor("uciok")
            netOptionsFor(settings.kind, pack::stockfishNetOptions).forEach(::send)
            applyOptions(settings)
            send("isready")
            waitFor("readyok")
        } catch (error: Throwable) {
            discard(proc) // a handshake that failed or was cut by stop() must not leave the process it spawned alive
            throw error
        }
        loadedKey = key
        logInfo("motor pronto $key", OnDemandNetEngine.ENGINE_LOG_TAG)
        statusListener("$key pronta.")
    }

    override suspend fun stop() {
        withContext(Dispatchers.IO) { stopProcess() }
    }

    override suspend fun bestMove(game: ChessGame): Move = withContext(Dispatchers.IO) {
        send("position fen ${game.fen()}")
        send(goCommand(activeSettings, nodesOnly = activeSettings.kind == EngineKind.HUMAN_MAIA))
        val line = waitForMoveLine()
        logInfo("Motor: $line")
        val uci = line.substringAfter("bestmove ").substringBefore(' ')
        if (uci.length < 4) error("O oponente não devolveu um lance.")
        uciToMove(uci)
    }

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = withContext(Dispatchers.IO) {
        send("position fen ${game.fen()}")
        send(if (activeSettings.kind == EngineKind.HUMAN_MAIA) "go nodes 1" else "go depth $depth")
        var score: Int? = null
        var pv = emptyList<String>()
        while (true) {
            val line = readLine() ?: break
            if (line.startsWith("info") && line.contains(" score cp ")) {
                score = line.substringAfter(" score cp ").substringBefore(' ').toIntOrNull()
                if (line.contains(" pv ")) pv = line.substringAfter(" pv ").trim().split(' ')
            }
            if (line.startsWith("bestmove")) break
        }
        EngineAnalysis(score, pv)
    }

    private fun stopProcess() {
        val proc = process
        process = null
        writer = null
        reader = null
        loadedKey = null
        // No "quit": writing or flushing to a frozen process with a full pipe blocks without limit. [killAndroidProcess] sends the
        // SIGKILL (on Android `destroyForcibly()` is only `destroy()`, a SIGTERM that a frozen process leaves pending, #1018).
        if (proc != null && !killAndroidProcess(proc)) logInfo("o processo do motor não morreu em tempo", OnDemandNetEngine.ENGINE_LOG_TAG)
    }

    /** Kills [proc] (this start's own process, never one a later start spawned) and forgets it only if it is still the current one. */
    private fun discard(proc: Process) {
        if (process === proc) {
            process = null
            writer = null
            reader = null
            loadedKey = null
        }
        if (!killAndroidProcess(proc)) logInfo("o processo do motor não morreu em tempo", OnDemandNetEngine.ENGINE_LOG_TAG)
    }

    private fun applyOptions(settings: EngineSettings) {
        if (settings.kind != EngineKind.STOCKFISH) return
        if (settings.elo < STOCKFISH_ELO_MIN) {
            send("setoption name Skill Level value ${settings.skillLevel.coerceIn(0, 20)}")
        } else {
            send("setoption name UCI_LimitStrength value true")
            send("setoption name UCI_Elo value ${settings.elo.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX)}")
        }
    }

    private fun goCommand(settings: EngineSettings, nodesOnly: Boolean): String =
        if (nodesOnly) "go nodes 1" else "go movetime ${settings.movetimeMs}"

    private fun loadedName(settings: EngineSettings): String = when (settings.kind) {
        EngineKind.HUMAN_MAIA -> "Maia ${maiaBinFor(settings.maiaRatingBin)}"
        EngineKind.STOCKFISH -> if (settings.elo < STOCKFISH_ELO_MIN) {
            "Stockfish skill ${settings.skillLevel}"
        } else {
            "Stockfish Elo ${settings.elo}"
        }
    }

    private fun send(cmd: String) {
        val out = writer ?: return
        out.write("$cmd\n")
        out.flush()
    }

    private fun readLine(): String? = reader?.readLine()

    private fun waitFor(token: String) {
        val seen = ArrayDeque<String>()
        while (true) {
            val line = readLine()
            if (line == null) {
                val exit = runCatching { process?.waitFor(1, TimeUnit.SECONDS); process?.exitValue() }.getOrNull()
                logError("Motor encerrou (exit=$exit) antes de '$token'. Saída: ${seen.joinToString(" | ")}")
                error("O motor encerrou antes de ficar pronto (código $exit). ${seen.lastOrNull() ?: ""}".trim())
            }
            seen.addLast(line)
            if (seen.size > 12) seen.removeFirst()
            if (line.contains(token)) {
                logInfo("Motor respondeu $token")
                return
            }
        }
    }

    private fun waitForMoveLine(): String {
        while (true) {
            val line = readLine() ?: error("O motor encerrou durante o lance.")
            if (line.startsWith("bestmove")) return line
        }
    }

    private fun uciToMove(uci: String): Move {
        val promo = if (uci.length == 5) uci[4] else null
        return Move(uci.substring(0, 2), uci.substring(2, 4), promo)
    }

}

/**
 * Motores embutidos no APK (ver tarefa `prepareEngines` no composeApp):
 * - binários em nativeLibraryDir (libstockfish.so, liblc0.so), onde o Android permite executar;
 * - pesos da Maia e NNUE do Stockfish: não vão no pacote; baixam do R2 sob demanda (#509, [EngineNets]).
 */
internal class EnginePack(
    private val context: Context,
    private val status: (String) -> Unit,
) {
    private val libDir = File(context.applicationInfo.nativeLibraryDir)

    init {
        // Versões antigas baixavam os motores para filesDir (~100 MB): libera o espaço.
        File(context.filesDir, "stockfish").deleteRecursively()
        File(context.filesDir, "lc0").deleteRecursively()
    }

    fun ensureLc0(): File = binary("liblc0.so", "Lc0")

    fun ensureStockfish(): File = binary("libstockfish.so", "Stockfish")

    /** Maia weights downloaded on demand (#509); the Lc0 reads the .pb.gz as is. [OnDemandNetEngine] only gets here with it cached. */
    fun ensureMaia(bin: Int = 1500): File {
        val key = maiaNetKey(maiaBinFor(bin))
        return File(Lc0Runtime.nets.cachedPath(key) ?: error("A rede $key ainda não foi baixada."))
    }

    /** UCI lines that point a lean Stockfish (built without embedded NNUE) to its downloaded nets; none for a full binary. */
    fun stockfishNetOptions(): List<String> {
        if (!isLeanStockfish(context)) return emptyList()
        return STOCKFISH_NET_KEYS.zip(STOCKFISH_NET_OPTIONS).map { (key, option) ->
            val file = Lc0Runtime.nets.cachedPath(key) ?: throw EngineNetMissingException("A rede $key ainda não foi baixada.")
            "setoption name $option value $file"
        }
    }

    companion object {
        /** Marker written by `prepareEngines` when libstockfish.so was built with NNUE_EMBEDDING_OFF. */
        fun isLeanStockfish(context: Context): Boolean = context.assets.list("engines")?.contains("lean-stockfish") == true

        /** Nets [settings] needs before the real engine can play: Maia weights, or the NNUE pair of a lean Stockfish. */
        fun netKeysFor(context: Context, settings: EngineSettings): List<String> =
            if (settings.kind == EngineKind.STOCKFISH && !isLeanStockfish(context)) emptyList() else netKeysFor(settings)
    }

    private fun binary(name: String, label: String): File {
        val file = File(libDir, name)
        if (!file.exists()) {
            error("$label não está no APK (${Build.SUPPORTED_ABIS.firstOrNull()}). Este build só inclui arm64.")
        }
        return file
    }
}
