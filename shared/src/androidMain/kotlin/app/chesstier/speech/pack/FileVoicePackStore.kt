package app.chesstier.speech.pack

import java.io.File

/** Cache do pacote de voz em arquivos sob [root] (no Android, uma pasta do app). */
class FileVoicePackStore(private val root: File) : VoicePackStore {
    private fun file(name: String): File? {
        val f = File(root, name)
        // Nome vindo de fora do app nunca sai de [root].
        return f.takeIf { it.canonicalPath.startsWith(root.canonicalPath + File.separator) }
    }

    override fun read(name: String): ByteArray? = runCatching { file(name)?.takeIf { it.isFile }?.readBytes() }.getOrNull()

    override fun write(name: String, bytes: ByteArray): String? = runCatching {
        val target = file(name) ?: return null
        target.parentFile?.mkdirs()
        // Grava num temporário e renomeia: um crash no meio não deixa MP3 pela metade.
        val tmp = File(target.path + ".part")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            tmp.delete()
            return null
        }
        target.path
    }.getOrNull()

    override fun pathOf(name: String): String? = file(name)?.takeIf { it.isFile }?.path

    override fun delete(name: String) {
        runCatching { file(name)?.delete() }
    }
}
