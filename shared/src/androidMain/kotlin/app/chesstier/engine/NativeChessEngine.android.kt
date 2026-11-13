package app.chesstier.engine

import android.content.Context
import android.os.Build
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.TimeUnit

object Lc0Runtime {
    var context: Context? = null
}

/**
 * Roda o Lc0 (com a rede Maia) ou o Stockfish embutidos no APK e fala UCI.
 * `go nodes 1` devolve o lance da rede, sem busca.
 */
actual class NativeChessEngine actual constructor() : ChessEngine {
    private val context = Lc0Runtime.context ?: error("Contexto Android ausente para a Maia.")
    private var statusListener: (String) -> Unit = {}
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var loadedKey: String? = null
    private var activeSettings = EngineSettings()
    private val random = kotlin.random.Random.Default

    override fun setStatusListener(listener: (String) -> Unit) {
        statusListener = listener
    }

    actual override suspend fun start(settings: EngineSettings) = withContext(Dispatchers.IO) {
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
        send("uci")
        waitFor("uciok")
        applyOptions(settings)
        send("isready")
        waitFor("readyok")
        loadedKey = key
        statusListener("$key pronta.")
    }

    actual override suspend fun stop() {
        withContext(Dispatchers.IO) { stopProcess() }
    }

    actual override suspend fun bestMove(game: ChessGame): Move = withContext(Dispatchers.IO) {
        send("position fen ${game.fen()}")
        send(goCommand(activeSettings, nodesOnly = activeSettings.kind == EngineKind.HUMAN_MAIA))
        val line = waitForMoveLine()
        logInfo("Motor: $line")
        val uci = line.substringAfter("bestmove ").substringBefore(' ')
        if (uci.length < 4) error("O oponente não devolveu um lance.")
        applyWeakPlay(game, uciToMove(uci), activeSettings.blunderRate, random)
    }

    actual override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = withContext(Dispatchers.IO) {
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
        try {
            send("quit")
        } catch (_: Exception) {
        }
        process?.destroy()
        process?.waitFor(2, TimeUnit.SECONDS)
        process = null
        writer = null
        reader = null
        loadedKey = null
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
 * - pesos da Maia em assets/maia, copiados uma vez para filesDir (o Lc0 precisa de um caminho).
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

    fun ensureMaia(bin: Int = 1500): File {
        val rating = maiaBinFor(bin)
        val name = "maia-$rating.pb" // o AAPT descompacta .gz dos assets; o Lc0 lê .pb puro
        val target = File(File(context.filesDir, "maia").apply { mkdirs() }, name)
        if (target.exists() && target.length() > 100_000) return target
        status("Preparando a Maia $rating…")
        val tmp = File(target.path + ".part")
        context.assets.open("maia/$name").use { input -> tmp.outputStream().use { input.copyTo(it) } }
        tmp.renameTo(target)
        return target
    }

    private fun binary(name: String, label: String): File {
        val file = File(libDir, name)
        if (!file.exists()) {
            error("$label não está no APK (${Build.SUPPORTED_ABIS.firstOrNull()}). Este build só inclui arm64.")
        }
        return file
    }
}
