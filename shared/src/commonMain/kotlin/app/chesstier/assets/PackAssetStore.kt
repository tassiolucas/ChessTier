package app.chesstier.assets

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [AssetStore] over a manifest: downloads each file of a tutor's pack, resuming partial files and checking sha256. */
class PackAssetStore(
    private val source: AssetSource,
    private val disk: AssetDisk,
    private val wifiOnly: () -> Boolean,
    private val onWifi: () -> Boolean,
) : AssetStore {
    private val _progress = MutableStateFlow(0f)
    override val progress: StateFlow<Float> = _progress
    private val lock = Mutex() // one writer per pack: concurrent callers wait and then find the files cached
    private var known: AssetManifest? = null

    override fun cachedPath(path: String): String? = disk.finalPath(path)

    override suspend fun ensurePack(tutorId: String): PackResult = lock.withLock {
        val manifest = known ?: source.manifest()?.let(AssetManifest::parse) ?: return PackResult.Failed("manifest unavailable")
        known = manifest
        val pack = manifest.packs[tutorId] ?: return PackResult.Failed("no pack for $tutorId")
        val missing = pack.files.filter { disk.finalPath(it.path) == null }
        if (missing.isEmpty()) return PackResult.Ready
        if (wifiOnly() && !onWifi()) return PackResult.WaitingForWifi
        val total = missing.sumOf { it.size }.toFloat()
        var done = 0L
        try {
            for (file in missing) {
                fetchFile(manifest.base, file, done, total)?.let { return PackResult.Failed(it) }
                done += file.size
            }
        } finally { _progress.value = 0f }
        PackResult.Ready
    }

    /** Null on success, else the reason. */
    private suspend fun fetchFile(base: String, file: AssetFile, before: Long, total: Float): String? {
        val from = disk.partSize(file.path).takeIf { it in 1 until file.size } ?: 0L.also { disk.resetPart(file.path) }
        var written = from
        val sink = object : AssetSink {
            override fun begin(resumed: Boolean) { if (!resumed) { disk.resetPart(file.path); written = 0 } }
            override fun write(bytes: ByteArray) { disk.appendPart(file.path, bytes); written += bytes.size; _progress.value = (before + written) / total }
        }
        if (!source.fetch(base + file.path, from, sink)) return "download interrupted" // part kept: next call resumes
        if (disk.partSize(file.path) != file.size || disk.sha256OfPart(file.path) != file.sha256) {
            disk.discardPart(file.path)
            return "sha256 mismatch for ${file.path}"
        }
        disk.commit(file.path)
        return null
    }

    override suspend fun clear() = lock.withLock { known = null; disk.clear() }
}

/** Platforms without a disk cache yet: nothing is cached and nothing is downloaded, so videos are skipped. */
object NoAssetStore : AssetStore {
    override val progress: StateFlow<Float> = MutableStateFlow(0f)
    override fun cachedPath(path: String): String? = null
    override suspend fun ensurePack(tutorId: String): PackResult = PackResult.Failed("no asset cache on this platform")
    override suspend fun clear() = Unit
}
