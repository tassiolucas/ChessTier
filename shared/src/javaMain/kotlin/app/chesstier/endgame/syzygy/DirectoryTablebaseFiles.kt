package app.chesstier.endgame.syzygy

import java.io.File

/** Reads table files from a downloaded pack directory. Names with a path part are refused (boundary). */
class DirectoryTablebaseFiles(private val dir: File) : TablebaseFiles {
    override fun read(name: String): ByteArray? {
        if (name.isEmpty() || name.any { it == '/' || it == '\\' } || name.startsWith(".")) return null
        val file = File(dir, name)
        return if (file.isFile) file.readBytes() else null
    }
}
