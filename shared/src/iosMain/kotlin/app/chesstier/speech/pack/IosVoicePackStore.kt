package app.chesstier.speech.pack

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy

/** Cache do pacote de voz na pasta Caches do app (o sistema pode limpar; o pacote é baixado de novo). */
@OptIn(ExperimentalForeignApi::class)
class IosVoicePackStore(
    private val root: String = (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String) + "/voicepack",
) : VoicePackStore {
    private val files = NSFileManager.defaultManager

    // Só nomes que o repositório gera: <coach>/<versão>/(manifest.json | <sha256>.mp3). Nada de ".." ou "/" soltos.
    private companion object {
        val SAFE_NAME = Regex("""[a-z0-9_-]+/[0-9]+/(manifest\.json|[0-9a-f]{64}\.mp3)""")
    }

    private fun pathFor(name: String): String? = if (SAFE_NAME.matches(name)) "$root/$name" else null

    override fun read(name: String): ByteArray? {
        val path = pathFor(name) ?: return null
        val data = NSData.dataWithContentsOfFile(path) ?: return null
        val out = ByteArray(data.length.toInt())
        if (out.isNotEmpty()) out.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        return out
    }

    override fun write(name: String, bytes: ByteArray): String? {
        val path = pathFor(name) ?: return null
        val dir = path.substringBeforeLast('/')
        files.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
        val data = if (bytes.isEmpty()) NSData() else bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        // atomically = true grava num temporário e renomeia.
        return if (data.writeToFile(path, atomically = true)) path else null
    }

    override fun pathOf(name: String): String? = pathFor(name)?.takeIf { files.fileExistsAtPath(it) }

    override fun delete(name: String) {
        pathFor(name)?.let { files.removeItemAtPath(it, error = null) }
    }
}
