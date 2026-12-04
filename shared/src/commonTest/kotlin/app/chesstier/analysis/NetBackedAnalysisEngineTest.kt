package app.chesstier.analysis

import app.chesstier.assets.FakeDisk
import app.chesstier.assets.FakeSource
import app.chesstier.chess.ChessGame
import app.chesstier.engine.EngineNets
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val GOOD_SHA = "84d89877f0d4041efb6bf91a16f0248f2fd573e6af05c19f96bedb9f882f7882" // sha256("0123456789")
private const val NET_PATH = "v1/engines/maia/maia-1500.pb.gz"
private val KEYS = listOf("maia/1500")

private fun manifest() =
    """{"version":1,"base":"https://x.test/","packs":{},"engines":{"maia/1500":{"path":"$NET_PATH","size":10,"sha256":"$GOOD_SHA"}}}"""

private class CountingAnalyst : AnalysisEngine {
    override val name = "fake"
    var calls = 0
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        calls++
        return PositionAnalysis(fen, emptyList(), 1)
    }
}

/** Sem AC-… dedicado no livro (#842); critério do pedido: o analista pede o download pelo mesmo serviço do adversário e analisa quando a rede chega. O estado casa com o AC-REV-12 (#834). */
@OptIn(ExperimentalCoroutinesApi::class)
class NetBackedAnalysisEngineTest {
    private val fen = ChessGame.STARTING_FEN

    private fun nets(source: FakeSource, disk: FakeDisk = FakeDisk(), wifiOnly: Boolean = false, onWifi: Boolean = true) =
        EngineNets(source, disk, { wifiOnly }, { onWifi })

    @Test fun analystWithoutNetAsksForTheDownloadThenAnalysesWhenItArrives() = runTest {
        val source = FakeSource(manifest = manifest())
        val analyst = CountingAnalyst()
        val logs = mutableListOf<String>()
        val engine = NetBackedAnalysisEngine(analyst, nets(source), { KEYS }, this, log = { logs += it })

        val e = assertFailsWith<AnalysisUnavailableException> { engine.analyse(fen) }
        assertEquals(AnalysisUnavailableReason.DOWNLOADING_ENGINE, e.reason)
        assertEquals(AnalysisAvailability.Unavailable(AnalysisUnavailableReason.DOWNLOADING_ENGINE), engine.availability.value)
        assertEquals(0, analyst.calls)

        advanceUntilIdle() // a rede chega
        assertEquals(AnalysisAvailability.Ready, engine.availability.value)
        assertNotNull(engine.analyse(fen))
        assertEquals(1, analyst.calls)
        assertTrue(logs.any { it.startsWith("analista sem rede maia/1500") }, logs.toString())
        assertTrue(logs.any { it.startsWith("analista: rede pronta") }, logs.toString())
    }

    @Test fun cachedNetAnalysesRightAwayWithoutDownloading() = runTest {
        val disk = FakeDisk().also { it.done[NET_PATH] = "0123456789".encodeToByteArray() }
        val source = FakeSource(manifest = manifest())
        val engine = NetBackedAnalysisEngine(CountingAnalyst(), nets(source, disk), { KEYS }, this, log = {})
        assertNotNull(engine.analyse(fen))
        assertTrue(source.offsets.isEmpty())
    }

    @Test fun wifiOnlyOptionIsRespectedAndNothingIsDownloaded() = runTest {
        val source = FakeSource(manifest = manifest())
        val engine = NetBackedAnalysisEngine(CountingAnalyst(), nets(source, wifiOnly = true, onWifi = false), { KEYS }, this, log = {})
        assertFailsWith<AnalysisUnavailableException> { engine.analyse(fen) }
        advanceUntilIdle()
        assertTrue(source.offsets.isEmpty())
        assertEquals(AnalysisAvailability.Unavailable(AnalysisUnavailableReason.WAITING_WIFI), engine.availability.value)
    }

    @Test fun offlineIsReportedAndTheNextAnalysisAsksAgain() = runTest {
        val source = FakeSource(manifest = null)
        val engine = NetBackedAnalysisEngine(CountingAnalyst(), nets(source), { KEYS }, this, log = {})
        assertFailsWith<AnalysisUnavailableException> { engine.analyse(fen) }
        advanceUntilIdle()
        assertEquals(AnalysisAvailability.Unavailable(AnalysisUnavailableReason.OFFLINE), engine.availability.value)
        source.manifest = manifest() // a rede voltou
        assertFailsWith<AnalysisUnavailableException> { engine.analyse(fen) }
        advanceUntilIdle()
        assertNotNull(engine.analyse(fen))
    }

    @Test fun concurrentRequestsDownloadOnlyOnce() = runTest {
        val source = FakeSource(manifest = manifest())
        val shared = nets(source)
        val engine = NetBackedAnalysisEngine(CountingAnalyst(), shared, { KEYS }, this, log = {})
        repeat(3) { assertFailsWith<AnalysisUnavailableException> { engine.analyse(fen) } }
        advanceUntilIdle()
        shared.ensure(KEYS) // o motor adversário pedindo as mesmas redes depois não baixa de novo
        assertEquals(1, source.offsets.size)
    }

    @Test fun queueTurnsUnavailableIntoNullWithoutCachingAndAnalysesAfterTheNet() = runTest {
        val engine = NetBackedAnalysisEngine(CountingAnalyst(), nets(FakeSource(manifest = manifest())), { KEYS }, this, log = {})
        val queue = AnalysisQueue(engine)
        assertNull(queue.position(fen))
        assertEquals(AnalysisAvailability.Unavailable(AnalysisUnavailableReason.DOWNLOADING_ENGINE), queue.availability.value)
        advanceUntilIdle()
        assertNotNull(queue.position(fen))
        assertEquals(AnalysisAvailability.Ready, queue.availability.value)
    }
}
