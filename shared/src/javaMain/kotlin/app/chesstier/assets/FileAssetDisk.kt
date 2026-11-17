package app.chesstier.assets

import java.io.File
import java.security.MessageDigest

/** Cache under [root]; shared by the Android and desktop source sets. Partial files end in ".part". */
class FileAssetDisk(private val root: File) : AssetDisk {
    private fun file(path: String) = File(root, path)
    private fun part(path: String) = File(root, "$path.part")

    override fun finalPath(path: String): String? = file(path).takeIf { it.isFile }?.path
    override fun read(path: String): ByteArray? = file(path).takeIf { it.isFile }?.readBytes()
    override fun partSize(path: String): Long = part(path).takeIf { it.isFile }?.length() ?: 0L
    override fun resetPart(path: String) { part(path).apply { parentFile?.mkdirs() }.writeBytes(ByteArray(0)) }
    override fun appendPart(path: String, bytes: ByteArray) { part(path).apply { parentFile?.mkdirs() }.appendBytes(bytes) }

    override fun sha256OfPart(path: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        part(path).inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    override fun commit(path: String) {
        val target = file(path)
        target.delete()
        check(part(path).renameTo(target)) { "cannot move $path into the cache" }
    }

    override fun discardPart(path: String) { part(path).delete() }
    override fun clear() { root.deleteRecursively() }
}
