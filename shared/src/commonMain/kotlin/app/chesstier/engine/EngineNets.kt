package app.chesstier.engine

import app.chesstier.assets.AssetDisk
import app.chesstier.assets.AssetManifest
import app.chesstier.assets.AssetSource
import app.chesstier.assets.enginePathOf
import app.chesstier.assets.fetchVerified
import app.chesstier.assets.maiaNetKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Networks of the Stockfish 16.1 build we ship; the binary no longer embeds them (#509). Keys are manifest keys. */
val STOCKFISH_NET_KEYS = listOf("stockfish/nn-b1a57edbea57", "stockfish/nn-baff1ede1f90")

/** UCI option that takes the file of each Stockfish net, in the order of [STOCKFISH_NET_KEYS] (big, small). */
val STOCKFISH_NET_OPTIONS = listOf("EvalFile", "EvalFileSmall")

/** Net keys the engine needs to play with [settings]. */
fun netKeysFor(settings: EngineSettings): List<String> = when (settings.kind) {
    EngineKind.HUMAN_MAIA -> listOf(maiaNetKey(maiaBinFor(settings.maiaRatingBin)))
    EngineKind.STOCKFISH -> STOCKFISH_NET_KEYS
}

/** A rede que o motor precisa não está no disco (ainda não baixada ou recém-descartada por estar corrompida): esperado, a fila baixa de novo. */
class EngineNetMissingException(message: String) : IllegalStateException(message)

sealed interface NetResult {
    data object Ready : NetResult
    data object WaitingForWifi : NetResult
    data class Failed(val reason: String) : NetResult
}

/** Engine networks downloaded on demand from the `engines` section of assets.json, verified by sha256. */
class EngineNets(
    private val source: AssetSource,
    private val disk: AssetDisk,
    private val wifiOnly: () -> Boolean,
    private val onWifi: () -> Boolean,
) {
    private val lock = Mutex()
    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress

    /** Local file of a verified net, or null. Never touches the network. */
    fun cachedPath(key: String): String? = enginePathOf(key)?.let(disk::finalPath)

    fun allCached(keys: List<String>) = keys.all { cachedPath(it) != null }

    /**
     * Checks the cached files of [keys] and deletes those that are surely corrupt; returns the deleted keys. Meant to run
     * only after the engine failed with files in place (the nets are big), never on every start. Takes the same lock as
     * [ensure], so a download of the analyst waits for it and then finds the files it needs.
     *
     * What a file must hash to: a Stockfish net carries the first 12 hex digits of its sha256 in its name, so it is
     * checked even without internet. A Maia net has no hash in its name and the app keeps none: it is checked against the
     * manifest, and without the manifest it is kept (a file that cannot be checked is never deleted).
     */
    suspend fun discardCorrupt(keys: List<String>): List<String> = lock.withLock {
        var manifest: AssetManifest? = null
        var manifestAsked = false
        val removed = mutableListOf<String>()
        for (key in keys) {
            val path = enginePathOf(key) ?: continue
            if (disk.finalPath(path) == null) continue
            val prefix = key.takeIf { it.startsWith("stockfish/nn-") }?.substringAfter("nn-")
            val expected: String? = prefix ?: run {
                if (!manifestAsked) { manifestAsked = true; manifest = source.manifest()?.let(AssetManifest::parse) }
                manifest?.engines?.get(key)?.sha256
            }
            if (expected == null) continue
            val actual = disk.sha256OfFinal(path) ?: continue
            val good = if (prefix != null) actual.startsWith(prefix) else actual == expected
            if (!good) { disk.delete(path); removed += key }
        }
        removed
    }

    /** Downloads the missing nets (resuming partial files). Never throws except on cancellation. */
    suspend fun ensure(keys: List<String>): NetResult = lock.withLock {
        val missing = keys.filter { cachedPath(it) == null }
        if (missing.isEmpty()) return NetResult.Ready
        if (wifiOnly() && !onWifi()) return NetResult.WaitingForWifi
        val manifest = source.manifest()?.let(AssetManifest::parse) ?: return NetResult.Failed("manifest unavailable")
        val entries = missing.map { key -> key to (manifest.engines[key] ?: return NetResult.Failed("no net $key")) }
        val total = entries.sumOf { it.second.size }.toFloat()
        var done = 0L
        try {
            for ((_, e) in entries) {
                fetchVerified(source, disk, manifest.base + e.path, e.path, e.size, e.sha256) { _progress.value = (done + it) / total }
                    ?.let { return NetResult.Failed(it) }
                done += e.size
            }
        } finally { _progress.value = 0f }
        NetResult.Ready
    }
}

/** UCI lines that point Stockfish to its nets; other engines get none and [options] is not even asked (it needs the Stockfish nets). */
fun netOptionsFor(kind: EngineKind, options: () -> List<String>): List<String> =
    if (kind == EngineKind.STOCKFISH) options() else emptyList()
