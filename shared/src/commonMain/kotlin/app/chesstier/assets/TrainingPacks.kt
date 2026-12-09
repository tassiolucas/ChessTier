package app.chesstier.assets

import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackCheck
import app.chesstier.training.pack.TrainingPackReader

/** Where the content of a training pack came from. */
enum class TrainingOrigin { Downloaded, Cached, Embedded }

/** Opaque JSON of a training pack (schema #443 is validated by the consumer, not here). */
data class TrainingPackContent(val json: String, val origin: TrainingOrigin)

/** Minimal packs shipped inside the app so training works offline. */
fun interface EmbeddedTrainingPacks {
    suspend fun json(track: String, id: String): String?
}

/**
 * Training packs listed in assets.json under `training`, downloaded with sha256 (same mechanism as #311).
 * Order: up-to-date cache, fresh download, older cache, embedded pack. Never throws and never blocks on a missing network.
 */
class TrainingPackRepository(
    private val source: AssetSource,
    private val disk: AssetDisk,
    private val embedded: EmbeddedTrainingPacks,
    private val wifiOnly: () -> Boolean,
    private val onWifi: () -> Boolean,
) {
    suspend fun load(track: String, id: String): TrainingPackContent? {
        val manifest = source.manifest()?.let(AssetManifest::parse)
        val entry = manifest?.training?.get("$track/$id")
        if (entry != null) {
            val cached = disk.read(entry.path)
            if (cached != null && sha256Hex(cached) == entry.sha256) return cached.content(TrainingOrigin.Cached)
            val allowed = !wifiOnly() || onWifi()
            if (allowed && fetchVerified(source, disk, manifest.base + entry.path, entry.path, entry.size, entry.sha256) == null) {
                disk.read(entry.path)?.let { return it.content(TrainingOrigin.Downloaded) }
            }
            // any failure: a stale cached copy still beats the embedded one
            cached?.let { return it.content(TrainingOrigin.Cached) }
        } else if (manifest == null) {
            // offline: what a previous run committed, by the conventional path
            disk.read("v1/training/$track/$id.json")?.let { return it.content(TrainingOrigin.Cached) }
        }
        return embedded.json(track, id)?.let { TrainingPackContent(it, TrainingOrigin.Embedded) }
    }

    private fun ByteArray.content(origin: TrainingOrigin) = TrainingPackContent(decodeToString(), origin)
}

/**
 * What the Academy training screens use for the three tracks (openings, middlegame, endgames), AC-ACA-03: the pack comes
 * from [repository] (R2 by assets.json, sha256, cache, older cache) and, when that content is unreadable or fails the
 * content check, from the embedded pack. [repository] null = platform without a disk cache: embedded only.
 */
class TrainingPackLibrary(
    private val repository: TrainingPackRepository?,
    private val embedded: EmbeddedTrainingPacks,
) {
    /** A trainable pack, or null when neither the downloaded/cached nor the embedded content is playable. */
    suspend fun pack(track: String, id: String): TrainingPack? =
        repository?.load(track, id)?.json?.let(::playable) ?: embedded.json(track, id)?.let(::playable)

    private fun playable(json: String): TrainingPack? =
        TrainingPackReader.parse(json)?.takeIf { TrainingPackCheck.problems(it).isEmpty() }
}
