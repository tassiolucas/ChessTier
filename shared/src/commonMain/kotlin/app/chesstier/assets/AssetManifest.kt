package app.chesstier.assets

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AssetFile(val path: String, val kind: String, val size: Long, val sha256: String)

@Serializable
data class AssetPack(val tutor: String, val files: List<AssetFile>)

@Serializable
data class AssetManifest(val version: Int, val base: String, val packs: Map<String, AssetPack>) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val hex = Regex("[0-9a-f]{64}")

        /** Boundary: anything malformed (JSON, hash shape, path escaping the cache, non-https base) is rejected as a whole. */
        fun parse(text: String): AssetManifest? {
            val m = runCatching { json.decodeFromString(serializer(), text) }.getOrNull() ?: return null
            val ok = m.version >= 1 && m.base.startsWith("https://") && m.base.endsWith("/") &&
                m.packs.values.all { p -> p.files.all { it.size > 0 && hex.matches(it.sha256) && safe(it.path) } }
            return m.takeIf { ok }
        }

        private fun safe(path: String) = path.isNotEmpty() && !path.startsWith("/") && !path.contains("\\") &&
            path.split('/').none { it.isEmpty() || it == ".." || it == "." }
    }
}
