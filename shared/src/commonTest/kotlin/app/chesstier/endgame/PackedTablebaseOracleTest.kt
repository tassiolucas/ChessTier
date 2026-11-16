package app.chesstier.endgame

import app.chesstier.assets.AssetStore
import app.chesstier.assets.PackResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val FOUR = "8/8/8/4k3/8/8/4K3/R7 w - - 0 1"        // 3 pieces
private const val SIX = "8/8/8/4kn2/8/8/3QK3/R7 w - - 0 1" // 5 pieces

private class FakeStore(private val cached: Map<String, String>) : AssetStore {
    var ensured = mutableListOf<String>()
    override val progress: StateFlow<Float> = MutableStateFlow(0f)
    override fun cachedPath(path: String): String? = cached[path]
    override suspend fun ensurePack(tutorId: String): PackResult { ensured += tutorId; return PackResult.Ready }
    override suspend fun clear() = Unit
}

private fun fixed(outcome: EndgameOutcome?) = object : EndgameOracle {
    override suspend fun probe(fen: String) = outcome?.let { EndgameVerdict(it) }
}

class PackedTablebaseOracleTest {
    private val pack = mapOf("v1/tablebase/syzygy-34/KRvK.rtbw" to "/cache/v1/tablebase/syzygy-34/KRvK.rtbw")

    @Test
    fun usesThePackOracleForUpToFourPiecesWhenThePackIsOnDisk() = runTest {
        val dirs = mutableListOf<String>()
        val oracle = PackedTablebaseOracle(FakeStore(pack), { dirs += it; fixed(EndgameOutcome.WIN) }, fixed(EndgameOutcome.DRAW))
        assertEquals(EndgameOutcome.WIN, oracle.probe(FOUR)?.outcome)
        assertEquals(listOf("/cache/v1/tablebase/syzygy-34"), dirs)
    }

    @Test
    fun fallsBackToTheEngineOracleWithoutThePack() = runTest {
        val oracle = PackedTablebaseOracle(FakeStore(emptyMap()), { fixed(EndgameOutcome.WIN) }, fixed(EndgameOutcome.DRAW))
        assertEquals(EndgameOutcome.DRAW, oracle.probe(FOUR)?.outcome)
    }

    @Test
    fun fallsBackAboveFourPiecesAndWhenThePackLacksTheTable() = runTest {
        val withPack = PackedTablebaseOracle(FakeStore(pack), { fixed(EndgameOutcome.WIN) }, fixed(EndgameOutcome.DRAW))
        assertEquals(EndgameOutcome.DRAW, withPack.probe(SIX)?.outcome)
        val missingTable = PackedTablebaseOracle(FakeStore(pack), { fixed(null) }, fixed(EndgameOutcome.LOSS))
        assertEquals(EndgameOutcome.LOSS, missingTable.probe(FOUR)?.outcome)
        assertNull(PackedTablebaseOracle(FakeStore(pack), { null }, fixed(null)).probe(FOUR))
    }

    @Test
    fun prepareDownloadsTheTablebasePack() = runTest {
        val store = FakeStore(emptyMap())
        PackedTablebaseOracle(store, { null }, fixed(null)).prepare()
        assertEquals(listOf("tablebase-34"), store.ensured)
    }
}
