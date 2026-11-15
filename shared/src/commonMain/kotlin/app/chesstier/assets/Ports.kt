package app.chesstier.assets

class AssetManifest { companion object { fun parse(text: String): AssetManifest? = null } }
interface AssetDisk {
    fun finalPath(path: String): String?
    fun partSize(path: String): Long
    fun resetPart(path: String)
    fun appendPart(path: String, bytes: ByteArray)
    fun sha256OfPart(path: String): String
    fun commit(path: String)
    fun discardPart(path: String)
    fun clear()
}
interface AssetSink { fun begin(resumed: Boolean); fun write(bytes: ByteArray) }
interface AssetSource {
    suspend fun manifest(): String?
    suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean
}
fun sha256Hex(bytes: ByteArray): String = ""
