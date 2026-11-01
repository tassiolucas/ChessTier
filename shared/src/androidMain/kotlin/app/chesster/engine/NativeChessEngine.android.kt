package app.chesster.engine

import android.content.Context
import android.os.Build
import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

object Lc0Runtime {
    var context: Context? = null
}

/**
 * Baixa o Lc0 oficial e a rede Maia antes da partida e fala UCI.
 * `go nodes 1` devolve o lance da rede, sem busca.
 */
actual class NativeChessEngine actual constructor() : ChessEngine {
    private val context = Lc0Runtime.context ?: error("Contexto Android ausente para a Maia.")
    private val gate = Mutex()
    private var statusListener: (String) -> Unit = {}
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var loadedKey: String? = null
    private var activeSettings = EngineSettings()

    override val preparesBinaries: Boolean = true

    override fun setStatusListener(listener: (String) -> Unit) {
        statusListener = listener
    }

    override suspend fun prepare(settings: EngineSettings) = withContext(Dispatchers.IO) {
        gate.withLock {
            val pack = EnginePack(context, statusListener)
            when (settings.kind) {
                EngineKind.HUMAN_MAIA -> {
                    val bin = maiaBinFor(settings.maiaRatingBin)
                    statusListener("Baixando o Lc0…")
                    pack.ensureLc0()
                    statusListener("Baixando a Maia $bin…")
                    pack.ensureMaia(bin)
                    statusListener("Maia $bin pronta.")
                }
                EngineKind.STOCKFISH -> {
                    statusListener("Baixando o Stockfish…")
                    pack.ensureStockfish()
                    statusListener("Stockfish pronto.")
                }
            }
        }
    }

    actual override suspend fun start(settings: EngineSettings) = withContext(Dispatchers.IO) {
        gate.withLock { startLocked(settings) }
    }

    private fun startLocked(settings: EngineSettings) {
        activeSettings = settings
        val key = loadedName(settings)
        if (process?.isAlive == true && loadedKey == key) {
            statusListener("$key pronta.")
            return
        }
        stopProcess()
        val pack = EnginePack(context, statusListener)
        val command = when (settings.kind) {
            EngineKind.HUMAN_MAIA -> {
                val bin = maiaBinFor(settings.maiaRatingBin)
                statusListener("Baixando o Lc0…")
                val binary = pack.ensureLc0()
                statusListener("Baixando a Maia $bin…")
                val weights = pack.ensureMaia(bin)
                statusListener("Carregando a Maia $bin…")
                listOf(linkerFor(binary), binary.absolutePath, "--weights=${weights.absolutePath}")
            }
            EngineKind.STOCKFISH -> {
                statusListener("Baixando o Stockfish…")
                val binary = pack.ensureStockfish()
                statusListener("Carregando o Stockfish…")
                listOf(linkerFor(binary), binary.absolutePath)
            }
        }
        val proc = ProcessBuilder(command).redirectErrorStream(true).start()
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
        val uci = line.substringAfter("bestmove ").substringBefore(' ')
        if (uci.length < 4) error("O oponente não devolveu um lance.")
        uciToMove(uci)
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

    private fun goCommand(settings: EngineSettings, nodesOnly: Boolean): String = when {
        nodesOnly -> "go nodes 1"
        settings.depth != null -> "go depth ${settings.depth.coerceIn(1, 20)}"
        else -> "go movetime ${settings.movetimeMs}"
    }

    private fun loadedName(settings: EngineSettings): String = when (settings.kind) {
        EngineKind.HUMAN_MAIA -> "Maia ${maiaBinFor(settings.maiaRatingBin)}"
        EngineKind.STOCKFISH -> if (settings.elo < STOCKFISH_ELO_MIN) {
            "Stockfish skill ${settings.skillLevel}"
        } else {
            "Stockfish Elo ${settings.elo}"
        }
    }

    private fun linkerFor(binary: File): String =
        if (binary.name.contains("arm64") || binary.name.contains("armv8") || is64Bit()) {
            "/system/bin/linker64"
        } else {
            "/system/bin/linker"
        }

    private fun send(cmd: String) {
        val out = writer ?: return
        out.write("$cmd\n")
        out.flush()
    }

    private fun readLine(): String? = reader?.readLine()

    private fun waitFor(token: String) {
        while (true) {
            val line = readLine() ?: error("O motor encerrou antes de ficar pronto.")
            if (line.contains(token)) return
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

    private fun is64Bit(): Boolean = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
}

internal class EnginePack(
    private val context: Context,
    private val status: (String) -> Unit,
) {
    fun ensureLc0(): File {
        val entry = lc0Entry()
        val dir = File(context.filesDir, "lc0").apply { mkdirs() }
        val target = File(dir, File(entry).name)
        if (target.exists() && target.length() > 1_000_000) {
            target.setExecutable(true, false)
            return target
        }
        val apk = File(dir, "lc0-android.apk")
        download(LC0_APK, apk)
        status("Extraindo o Lc0…")
        extract(apk, entry, target)
        target.setExecutable(true, false)
        return target
    }

    fun ensureMaia(bin: Int = 1500): File {
        val rating = maiaBinFor(bin)
        val dir = File(context.filesDir, "lc0").apply { mkdirs() }
        val target = File(dir, "maia-$rating.pb.gz")
        if (target.exists() && target.length() > 100_000) return target
        var lastError: Exception? = null
        for (url in maiaUrls(rating)) {
            try {
                download(url, target)
                if (target.length() > 100_000) return target
            } catch (error: Exception) {
                lastError = error
                target.delete()
            }
        }
        throw lastError ?: IllegalStateException("Não foi possível baixar a Maia $rating.")
    }

    fun ensureStockfish(): File {
        val dir = File(context.filesDir, "stockfish").apply { mkdirs() }
        val name = if (isArm64()) "stockfish-arm64" else "stockfish-armv7"
        val target = File(dir, name)
        if (target.exists() && target.length() > 1_000_000) {
            target.setExecutable(true, false)
            return target
        }
        val archive = File(dir, "$name.tar")
        download(stockfishUrl(), archive)
        status("Extraindo o Stockfish…")
        extractTar(archive, "stockfish", target)
        target.setExecutable(true, false)
        return target
    }

    private fun lc0Entry(): String {
        val abis = Build.SUPPORTED_ABIS.toList()
        return when {
            abis.any { it == "arm64-v8a" } -> "lib/arm64-v8a/liblc0.so"
            abis.any { it.startsWith("armeabi") } -> "lib/armeabi-v7a/liblc0.so"
            else -> error("O Lc0 Android só tem binário ARM.")
        }
    }

    private fun isArm64(): Boolean = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }

    private fun stockfishUrl(): String =
        if (isArm64()) STOCKFISH_ARM64 else STOCKFISH_ARMV7

    private fun download(url: String, target: File) {
        val connection = open(url)
        try {
            if (connection.responseCode !in 200..299) {
                error("Download falhou (${connection.responseCode}) em $url")
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER)
                    var read = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (total > 0 && read % (256 * 1024) < n) {
                            status("Baixando ${target.name}: ${read * 100 / total}%")
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, hops: Int = 5): HttpURLConnection {
        if (hops == 0) error("Muitos redirecionamentos ao baixar.")
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 20_000
        connection.readTimeout = 120_000
        connection.connect()
        if (connection.responseCode in 300..399) {
            val next = connection.getHeaderField("Location") ?: error("Redirecionamento sem destino.")
            connection.disconnect()
            return open(next, hops - 1)
        }
        return connection
    }

    private fun extract(apk: File, entryName: String, target: File) {
        ZipInputStream(apk.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == entryName) {
                    FileOutputStream(target).use { out -> zip.copyTo(out) }
                    return
                }
            }
        }
        error("O pacote do Lc0 não contém $entryName.")
    }

    private fun extractTar(archive: File, nameHint: String, target: File) {
        archive.inputStream().buffered().use { input ->
            val header = ByteArray(512)
            while (true) {
                val read = input.read(header)
                if (read < 512) break
                val name = header.decodeToString(0, 100).trim('\u0000', ' ')
                if (name.isEmpty()) break
                val size = header.decodeToString(124, 136).trim('\u0000', ' ').toLongOrNull(8) ?: 0L
                val type = header[156].toInt().toChar()
                val padding = if (size == 0L) 0L else (512 - size % 512) % 512
                val match = type != '5' && name.contains(nameHint, ignoreCase = true) && !name.endsWith("/")
                if (match) {
                    FileOutputStream(target).use { out ->
                        var remaining = size
                        val buffer = ByteArray(DEFAULT_BUFFER)
                        while (remaining > 0) {
                            val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            remaining -= n
                        }
                    }
                    input.skip(padding)
                    return
                }
                var skip = size + padding
                while (skip > 0) {
                    val n = input.skip(skip)
                    if (n <= 0) break
                    skip -= n
                }
            }
        }
        error("O pacote do Stockfish não contém o binário.")
    }

    private companion object {
        const val DEFAULT_BUFFER = 16 * 1024
        const val LC0_APK =
            "https://github.com/LeelaChessZero/lc0/releases/download/v0.32.1/lc0-v0.32.1-android.apk"
        const val STOCKFISH_ARM64 =
            "https://github.com/official-stockfish/Stockfish/releases/download/sf_16.1/stockfish-android-armv8.tar"
        const val STOCKFISH_ARMV7 =
            "https://github.com/official-stockfish/Stockfish/releases/download/sf_16.1/stockfish-android-armv7-neon.tar"
        fun maiaUrls(bin: Int) = listOf(
            "https://media.githubusercontent.com/media/CSSLab/maia-chess/master/maia_weights/maia-$bin.pb.gz",
            "https://github.com/CSSLab/maia-chess/raw/master/maia_weights/maia-$bin.pb.gz",
        )
    }
}
