package app.chesstier.endgame.syzygy

import app.chesstier.endgame.EndgameOutcome
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DirectoryTablebaseFilesTest {
    @Test
    fun probesFromAPackDirectoryAndSaysNothingForAMissingOrEscapingName() = runTest {
        val dir = Files.createTempDirectory("syzygy-pack").toFile()
        val bytes = checkNotNull(javaClass.getResourceAsStream("/syzygy/KRvK.rtbw")).use { it.readBytes() }
        dir.resolve("KRvK.rtbw").writeBytes(bytes)
        val files = DirectoryTablebaseFiles(dir)

        assertContentEquals(bytes, files.read("KRvK.rtbw"))
        assertNull(files.read("KQvK.rtbw"))
        assertNull(files.read("../${dir.name}/KRvK.rtbw"))
        assertEquals(EndgameOutcome.WIN, SyzygyProber(files).probe("8/8/8/4k3/8/8/4K3/R7 w - - 0 1")?.outcome)
        dir.deleteRecursively()
    }
}
