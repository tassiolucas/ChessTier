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

    /** Streaming needs only the manifest, so it never takes [lock]: it must not wait for the download it runs beside. */
    override suspend fun remoteUrl(path: String): String? {
        val manifest = manifest() ?: return null
        return if (manifest.packs.values.any { p -> p.files.any { it.path == path } }) manifest.base + path else null
    }

    private suspend fun manifest(): AssetManifest? =
        known ?: source.manifest()?.let(AssetManifest::parse)?.also { known = it }

    override suspend fun ensurePack(tutorId: String): PackResult = lock.withLock {
        val manifest = manifest() ?: return PackResult.Failed("manifest unavailable")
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

    private suspend fun fetchFile(base: String, file: AssetFile, before: Long, total: Float): String? =
        fetchVerified(source, disk, base + file.path, file.path, file.size, file.sha256) { _progress.value = (before + it) / total }

    override suspend fun clear() = lock.withLock { known = null; disk.clear() }
}

/** Platforms without a disk cache yet: nothing is cached and nothing is downloaded, so videos are skipped. */
object NoAssetStore : AssetStore {
    override val progress: StateFlow<Float> = MutableStateFlow(0f)
    override fun cachedPath(path: String): String? = null
    override suspend fun ensurePack(tutorId: String): PackResult = PackResult.Failed("no asset cache on this platform")
    override suspend fun clear() = Unit
}

/** Downloads [url] into the part file of [path] (resuming), checks size and sha256, then commits. Null on success, else the reason. */
internal suspend fun fetchVerified(
    source: AssetSource, disk: AssetDisk, url: String, path: String, size: Long, sha256: String, onWritten: (Long) -> Unit = {},
): String? {
    val from = disk.partSize(path).takeIf { it in 1 until size } ?: 0L.also { disk.resetPart(path) }
    var written = from
    val sink = object : AssetSink {
        override fun begin(resumed: Boolean) { if (!resumed) { disk.resetPart(path); written = 0 } }
        override fun write(bytes: ByteArray) { disk.appendPart(path, bytes); written += bytes.size; onWritten(written) }
    }
    if (!source.fetch(url, from, sink)) return "download interrupted" // part kept: next call resumes
    if (disk.partSize(path) != size || disk.sha256OfPart(path) != sha256) {
        disk.discardPart(path)
        return "sha256 mismatch for $path"
    }
    disk.commit(path)
    return null
}
