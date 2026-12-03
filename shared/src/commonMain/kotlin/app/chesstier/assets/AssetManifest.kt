package app.chesstier.assets

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AssetFile(val path: String, val kind: String, val size: Long, val sha256: String)

/** [tutor] is null for packs that are not a tutor's (e.g. the tablebase): the live manifest has them (#476). */
@Serializable
data class AssetPack(val tutor: String? = null, val files: List<AssetFile>)

@Serializable
data class TrainingEntry(val version: Int, val path: String, val size: Long, val sha256: String)

/** Engine network (#509): a Maia weights file or a Stockfish NNUE. [path] is always [enginePathOf] of its key. */
@Serializable
data class EngineNetEntry(val path: String, val size: Long, val sha256: String)

/** Manifest key of a Maia network: "maia/<rating bin>". */
fun maiaNetKey(bin: Int) = "maia/$bin"

/** Conventional object key of an engine net, so the cache can be found offline without the manifest; null for a malformed key. */
fun enginePathOf(key: String): String? = when {
    Regex("maia/[0-9]{4}").matches(key) -> "v1/engines/maia/maia-${key.substringAfter('/')}.pb.gz"
    Regex("stockfish/nn-[0-9a-f]{12}").matches(key) -> "v1/engines/${key}.nnue"
    else -> null
}

/** Tracks of training content (#444); the manifest key of a pack is "<track>/<id>". */
val TRAINING_TRACKS = setOf("openings", "middlegame", "endgames")

@Serializable
data class AssetManifest(
    val version: Int,
    val base: String,
    val packs: Map<String, AssetPack>,
    val training: Map<String, TrainingEntry> = emptyMap(),
    val engines: Map<String, EngineNetEntry> = emptyMap(),
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val hex = Regex("[0-9a-f]{64}")

        /** Boundary: anything malformed (JSON, hash shape, path escaping the cache, non-https base) is rejected as a whole. */
        fun parse(text: String): AssetManifest? {
            val parsed = runCatching { json.decodeFromString(serializer(), text) }.getOrNull() ?: return null
            val m = parsed.copy(base = R2Hosts.migrate(parsed.base))
            val ok = m.version >= 1 && m.base.startsWith("https://") && m.base.endsWith("/") &&
                m.packs.values.all { p -> p.files.all { it.size > 0 && hex.matches(it.sha256) && safe(it.path) } } &&
                m.training.all { (key, e) -> key.substringBefore('/') in TRAINING_TRACKS && key.count { it == '/' } == 1 &&
                    e.version >= 1 && e.size > 0 && hex.matches(e.sha256) && safe(e.path) } &&
                m.engines.all { (key, e) -> enginePathOf(key) == e.path && e.size > 0 && hex.matches(e.sha256) }
            return m.takeIf { ok }
        }

        private fun safe(path: String) = path.isNotEmpty() && !path.startsWith("/") && !path.contains("\\") &&
            path.split('/').none { it.isEmpty() || it == ".." || it == "." }
    }
}
