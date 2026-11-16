package app.chesstier.endgame

import app.chesstier.assets.AssetStore
import app.chesstier.assets.PackResult
import app.chesstier.endgame.syzygy.openSyzygyPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class PackedTablebaseOracleDiskTest {
    private class DiskStore(private val root: java.io.File) : AssetStore {
        override val progress: StateFlow<Float> = MutableStateFlow(0f)
        override fun cachedPath(path: String): String? = root.resolve(path).takeIf { it.isFile }?.path
        override suspend fun ensurePack(tutorId: String) = PackResult.Ready
        override suspend fun clear() = Unit
    }

    private val drawEngine = object : EndgameOracle {
        override suspend fun probe(fen: String) = EndgameVerdict(EndgameOutcome.DRAW)
    }
    private val krk = "8/8/8/4k3/8/8/4K3/R7 w - - 0 1" // theory: win for white

    @Test
    fun withTheFakePackOnDiskTheTablebaseIsUsedAndWithoutItTheFallbackAnswers() = runTest {
        val root = Files.createTempDirectory("pack-cache").toFile()
        val oracle = PackedTablebaseOracle(DiskStore(root), ::openSyzygyPack, drawEngine)
        assertEquals(EndgameOutcome.DRAW, oracle.probe(krk)?.outcome) // no pack yet

        val dir = root.resolve("v1/tablebase/syzygy-34").also { it.mkdirs() }
        dir.resolve("KRvK.rtbw").writeBytes(checkNotNull(javaClass.getResourceAsStream("/syzygy/KRvK.rtbw")).use { it.readBytes() })
        assertEquals(EndgameOutcome.WIN, oracle.probe(krk)?.outcome) // pack arrived: oracle picks it up
        root.deleteRecursively()
    }
}
