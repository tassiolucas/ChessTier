package app.chesstier.assets

import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import io.ktor.client.HttpClient
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.closeFile
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.fileHandleForWritingAtPath
import platform.Foundation.seekToEndOfFile
import platform.Foundation.writeData
import platform.posix.memcpy

/** Tag dos logs do iOS (`println` no Xcode/Console do aparelho). */
const val IOS_TAG = "ChessTier/iOS"

/** Cache de assets na pasta Caches do app (como o do Android em cacheDir). Arquivo parcial termina em ".part". */
@OptIn(ExperimentalForeignApi::class)
class IosAssetDisk(
    private val root: String = (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String) + "/assets",
) : AssetDisk {
    private val files = NSFileManager.defaultManager

    private fun file(path: String) = "$root/$path"
    private fun part(path: String) = "$root/$path.part"
    private fun sizeOf(p: String): Long =
        (files.attributesOfItemAtPath(p, error = null)?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L
    private fun ensureDir(p: String) {
        files.createDirectoryAtPath(p.substringBeforeLast('/'), withIntermediateDirectories = true, attributes = null, error = null)
    }

    override fun finalPath(path: String): String? = file(path).takeIf { files.fileExistsAtPath(it) }
    override fun read(path: String): ByteArray? = NSData.dataWithContentsOfFile(file(path))?.toBytes()
    override fun partSize(path: String): Long = part(path).takeIf { files.fileExistsAtPath(it) }?.let(::sizeOf) ?: 0L

    override fun resetPart(path: String) {
        val p = part(path)
        ensureDir(p)
        files.removeItemAtPath(p, error = null)
        files.createFileAtPath(p, contents = null, attributes = null)
    }

    override fun appendPart(path: String, bytes: ByteArray) {
        val p = part(path)
        if (!files.fileExistsAtPath(p)) { ensureDir(p); files.createFileAtPath(p, contents = null, attributes = null) }
        val handle = NSFileHandle.fileHandleForWritingAtPath(p)
        if (handle == null) { logError("não abriu $p para gravar", tag = IOS_TAG); return }
        handle.seekToEndOfFile()
        if (bytes.isNotEmpty()) handle.writeData(bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) })
        handle.closeFile()
    }

    override fun sha256OfPart(path: String): String {
        val data = NSData.dataWithContentsOfFile(part(path)) ?: return ""
        return sha256Hex(data.toBytes())
    }

    override fun sha256OfFinal(path: String): String? = NSData.dataWithContentsOfFile(file(path))?.let { sha256Hex(it.toBytes()) }

    override fun delete(path: String) { files.removeItemAtPath(file(path), error = null) }

    override fun commit(path: String) {
        val target = file(path)
        files.removeItemAtPath(target, error = null)
        check(files.moveItemAtPath(part(path), toPath = target, error = null)) { "cannot move $path into the cache" }
    }

    override fun discardPart(path: String) { files.removeItemAtPath(part(path), error = null) }
    override fun clear() { files.removeItemAtPath(root, error = null) }

    private fun NSData.toBytes(): ByteArray {
        val out = ByteArray(length.toInt())
        if (out.isNotEmpty()) out.usePinned { memcpy(it.addressOf(0), bytes, length) }
        return out
    }
}

/**
 * Pacote de assets do iOS (vídeo de apresentação etc.), baixado da R2 por https (ATS ok) com o motor Darwin do Ktor.
 * Sem detector de rede ainda (ver `docs/specs/peso-do-app.md`): o download não espera pelo Wi-Fi (AC-VID-04: em qualquer rede).
 */
fun iosAssetStore(): AssetStore {
    logInfo("asset store ligado (Caches/assets)", IOS_TAG)
    return PackAssetStore(source = KtorAssetSource(HttpClient()), disk = IosAssetDisk(), wifiOnly = { false }, onWifi = { true })
}
