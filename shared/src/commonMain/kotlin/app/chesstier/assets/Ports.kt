package app.chesstier.assets

/** Disk cache of downloaded assets. A file is only visible ([finalPath]) after [commit], i.e. after its hash was checked. */
interface AssetDisk {
    fun finalPath(path: String): String?
    /** Bytes of a committed file, or null. */
    fun read(path: String): ByteArray?
    fun partSize(path: String): Long
    fun resetPart(path: String)
    fun appendPart(path: String, bytes: ByteArray)
    fun sha256OfPart(path: String): String
    fun commit(path: String)
    /** sha256 (hex) of a committed file, or null when there is none. Streams where the platform can; it can be slow on big nets. */
    fun sha256OfFinal(path: String): String? = read(path)?.let(::sha256Hex)
    /** Removes a committed file (and nothing else); no-op when it is not there. */
    fun delete(path: String)
    fun discardPart(path: String)
    fun clear()
}

/** Receives a download; [begin] says whether the server continued at the asked offset (false: starts over). */
interface AssetSink {
    fun begin(resumed: Boolean)
    fun write(bytes: ByteArray)
}

/** Network side. Both calls return normally on failure (null / false); they never throw except on cancellation. */
interface AssetSource {
    suspend fun manifest(): String?
    suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean
}
