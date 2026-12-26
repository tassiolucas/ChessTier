package app.chesstier.engine

import app.chesstier.assets.AssetManifest
import app.chesstier.assets.AssetSink
import app.chesstier.assets.AssetSource
import app.chesstier.assets.FakeDisk
import app.chesstier.assets.FakeSource
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val GOOD_SHA = "84d89877f0d4041efb6bf91a16f0248f2fd573e6af05c19f96bedb9f882f7882" // sha256("0123456789")
private const val MAIA_PATH = "v1/engines/maia/maia-1500.pb.gz"

private fun manifest(sha: String = GOOD_SHA, path: String = MAIA_PATH) =
    """{"version":1,"base":"https://x.test/","packs":{},"engines":{"maia/1500":{"path":"$path","size":10,"sha256":"$sha"}}}"""

private class RecordingEngine(val name: String) : ChessEngine {
    var started = 0
    var moves = 0
    override suspend fun start(settings: EngineSettings) { started++ }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move { moves++; return game.legalMoves().first() }
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
}

private val MAIA_1500 = EngineSettings(kind = EngineKind.HUMAN_MAIA, maiaRatingBin = 1500)

@OptIn(ExperimentalCoroutinesApi::class)
// Sem AC-… no livro de aceite para as redes sob demanda (#509); critério do pedido do Tássio: 1ª partida baixa as redes sem travar; sem rede, mensagem clara.
class OnDemandNetEngineTest {
    private fun nets(source: FakeSource, disk: FakeDisk = FakeDisk(), wifiOnly: Boolean = false, onWifi: Boolean = true) =
        EngineNets(source, disk, { wifiOnly }, { onWifi })

    @Test fun manifestRejectsEngineNetOutsideItsConventionalPath() {
        assertNotNull(AssetManifest.parse(manifest()))
        assertNull(AssetManifest.parse(manifest(path = "v1/engines/maia/other.pb.gz")))
        assertNull(AssetManifest.parse(manifest(path = "../x")))
        assertNull(AssetManifest.parse(manifest(sha = "abc")))
    }

    @Test fun downloadWithRightShaCachesTheNet() = runTest {
        val n = nets(FakeSource(manifest = manifest()))
        assertEquals(NetResult.Ready, n.ensure(listOf("maia/1500")))
        assertNotNull(n.cachedPath("maia/1500"))
    }

    @Test fun downloadWithWrongShaIsRejectedAndNotCached() = runTest {
        val n = nets(FakeSource(manifest = manifest(sha = "0".repeat(64))))
        assertTrue(n.ensure(listOf("maia/1500")) is NetResult.Failed)
        assertNull(n.cachedPath("maia/1500"))
    }

    @Test fun wifiOnlyWaitsWithoutDownloading() = runTest {
        val source = FakeSource(manifest = manifest())
        val n = nets(source, wifiOnly = true, onWifi = false)
        assertEquals(NetResult.WaitingForWifi, n.ensure(listOf("maia/1500")))
        assertTrue(source.offsets.isEmpty())
    }

    @Test fun withoutNetworkTheLightEngineKeepsTheGameGoing() = runTest {
        val real = RecordingEngine("real"); val light = RecordingEngine("light")
        val messages = mutableListOf<String>()
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null)), this)
        engine.setStatusListener { messages += it }
        engine.start(MAIA_1500)
        advanceUntilIdle()
        val move = engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertNotNull(move)
        assertEquals(1, light.moves)
        assertEquals(0, real.started + real.moves)
        assertEquals(OnDemandNetEngine.OFFLINE, messages.last())
    }

    @Test fun startDoesNotWaitForTheDownloadAndSwitchesWhenItEnds() = runTest {
        val real = RecordingEngine("real"); val light = RecordingEngine("light")
        val messages = mutableListOf<String>()
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = manifest())), this)
        engine.setStatusListener { messages += it }
        engine.start(MAIA_1500) // returns before the net is there
        assertEquals(OnDemandNetEngine.DOWNLOADING, messages.first())
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves)
        advanceUntilIdle()
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, real.moves)
        assertEquals(OnDemandNetEngine.READY, messages.last())
    }

    @Test fun cachedNetStartsTheRealEngineRightAway() = runTest {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = "0123456789".encodeToByteArray() }
        val real = RecordingEngine("real"); val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), disk), this)
        engine.start(MAIA_1500)
        assertEquals(1, real.started)
        assertEquals(0, light.started)
    }

    // #839 / AC-REV-01 (a revisão depende da rede do motor): o QA só distingue "sem Wi-Fi", "sem rede" e "baixou" pelo logcat ChessTier/Engine.
    private suspend fun kotlinx.coroutines.test.TestScope.logsOf(source: FakeSource, wifiOnly: Boolean = false, onWifi: Boolean = true): List<String> {
        val logs = mutableListOf<String>()
        val engine = OnDemandNetEngine(RecordingEngine("real"), RecordingEngine("light"), nets(source, wifiOnly = wifiOnly, onWifi = onWifi), this, log = { logs += it })
        engine.start(MAIA_1500)
        advanceUntilIdle()
        return logs
    }

    @Test fun logsTheNetDownloadFromStartToReady() = runTest {
        val logs = logsOf(FakeSource(manifest = manifest()))
        assertTrue(logs.any { it.startsWith("rede ausente maia/1500") }, logs.toString())
        assertTrue(logs.any { it == "rede pronta maia/1500" }, logs.toString())
    }

    @Test fun logsWhyTheNetDidNotComeWhenThereIsNoWifi() = runTest {
        val logs = logsOf(FakeSource(manifest = manifest()), wifiOnly = true, onWifi = false)
        assertTrue(logs.any { it.startsWith("rede aguardando wifi") && "maia/1500" in it }, logs.toString())
        assertTrue(logs.none { it.startsWith("rede pronta") }, logs.toString())
    }

    @Test fun logsTheFailureReasonWhenTheManifestIsUnreachable() = runTest {
        val logs = logsOf(FakeSource(manifest = null))
        assertTrue(logs.any { it == "rede falhou maia/1500: manifest unavailable" }, logs.toString())
    }

    @Test fun logsTheCachedNetWithoutDownloading() = runTest {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = "0123456789".encodeToByteArray() }
        val logs = mutableListOf<String>()
        OnDemandNetEngine(RecordingEngine("real"), RecordingEngine("light"), nets(FakeSource(manifest = null), disk), this, log = { logs += it }).start(MAIA_1500)
        assertEquals(listOf("rede em cache maia/1500"), logs)
    }

    @Test fun lightEngineTakesAFreeQueenAndAlwaysAnswers() = runTest {
        val game = ChessGame.fromFen("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1")
        assertEquals("d1d5", LightEngine().bestMove(game).uci())
        assertFalse(LightEngine().bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)).uci().isEmpty())
    }

    // AC-JOG-18: com a rede ausente ou corrompida o adversário sempre responde; o download ruim é descartado e refeito, com limite.
    private class FailingStartEngine : ChessEngine {
        var moves = 0
        override suspend fun start(settings: EngineSettings) { error("A rede maia/1500 ainda não foi baixada.") }
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame): Move { moves++; error("sem processo") }
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
    }

    /** Serves a corrupt body (right size, wrong bytes) for the first [bad] fetches, then the good one. */
    private class FlakySource(private val bad: Int, private val json: String = manifest()) : AssetSource {
        var fetches = 0
        override suspend fun manifest(): String? = json
        override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean {
            fetches++
            sink.begin(resumed = false)
            sink.write(if (fetches <= bad) "9999999999".encodeToByteArray() else "0123456789".encodeToByteArray())
            return true
        }
    }

    @Test fun realEngineThatCannotStartWithCachedNetFallsBackToLight() = runTest {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = "0123456789".encodeToByteArray() }
        val real = FailingStartEngine(); val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), disk), this)
        engine.start(MAIA_1500)
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves)
        assertEquals(0, real.moves)
    }

    @Test fun corruptDownloadIsDiscardedAndRetriedInTheSameGame() = runTest {
        val real = RecordingEngine("real"); val light = RecordingEngine("light")
        val source = FlakySource(bad = 2)
        val n = EngineNets(source, FakeDisk(), { false }, { true })
        val engine = OnDemandNetEngine(real, light, n, this)
        engine.start(MAIA_1500)
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves)
        advanceUntilIdle()
        assertEquals(3, source.fetches)
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, real.moves)
    }

    @Test fun staleHalfFileFromAnotherVersionDoesNotBlockTheNetForever() = runTest {
        val disk = FakeDisk().also { it.parts[MAIA_PATH] = "xxxx".encodeToByteArray() } // resume would give xxxx456789: wrong sha
        val n = nets(FakeSource(manifest = manifest()), disk)
        val engine = OnDemandNetEngine(RecordingEngine("real"), RecordingEngine("light"), n, this)
        engine.start(MAIA_1500)
        advanceUntilIdle()
        assertNotNull(n.cachedPath("maia/1500"))
    }

    @Test fun alwaysCorruptDownloadStopsAfterTheLimitAndNeverCachesTheFile() = runTest {
        val source = FlakySource(bad = Int.MAX_VALUE)
        val n = EngineNets(source, FakeDisk(), { false }, { true })
        val messages = mutableListOf<String>()
        val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(RecordingEngine("real"), light, n, this)
        engine.setStatusListener { messages += it }
        engine.start(MAIA_1500)
        advanceUntilIdle()
        assertEquals(OnDemandNetEngine.MAX_DOWNLOAD_ATTEMPTS, source.fetches)
        assertNull(n.cachedPath("maia/1500"))
        assertEquals(OnDemandNetEngine.OFFLINE, messages.last())
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves)
    }

    // AC-JOG-18: a Maia não pede as redes do Stockfish; falha do motor real não é refeita a cada lance; o real que falhou é parado.
    @Test fun maiaNeverAsksForTheStockfishNetOptions() {
        var asked = 0
        val opts = { asked++; listOf("setoption name EvalFile value /x") }
        assertEquals(emptyList(), netOptionsFor(EngineKind.HUMAN_MAIA, opts))
        assertEquals(0, asked)
        assertEquals(1, netOptionsFor(EngineKind.STOCKFISH, opts).size)
        assertEquals(1, asked)
    }

    private class CountingEngine(var failStart: Boolean = true) : ChessEngine {
        var starts = 0; var stops = 0
        override suspend fun start(settings: EngineSettings) { starts++; if (failStart) error("A rede stockfish/nn-b1a57edbea57 ainda não foi baixada.") }
        override suspend fun stop() { stops++ }
        override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
    }

    private fun cachedDisk() = FakeDisk().also { it.done[MAIA_PATH] = "0123456789".encodeToByteArray() }

    @Test fun realEngineThatFailedIsNotRestartedOnEveryMove() = runTest {
        val real = CountingEngine()
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = null), cachedDisk()), this)
        engine.start(MAIA_1500)
        repeat(3) { engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)) }
        assertEquals(1, real.starts)
    }

    @Test fun aNewStartTriesTheRealEngineAgain() = runTest {
        val real = CountingEngine()
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = null), cachedDisk()), this)
        engine.start(MAIA_1500)
        real.failStart = false
        engine.start(MAIA_1500)
        assertEquals(2, real.starts)
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(2, real.starts)
    }

    @Test fun realEngineIsRetriedWhenADownloadEndsAfterItFailed() = runTest {
        val real = CountingEngine()
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = manifest())), this)
        engine.start(MAIA_1500)
        advanceUntilIdle() // download ends: real is tried (and fails) once
        repeat(3) { engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)) }
        assertEquals(1, real.starts)
    }

    @Test fun realEngineThatFailedToStartIsStopped() = runTest {
        val real = CountingEngine()
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = null), cachedDisk()), this)
        engine.start(MAIA_1500)
        assertTrue(real.stops >= 1, "stops=${real.stops}")
    }

    @Test fun realEngineThatFailedMidGameIsStoppedAndStopStopsItToo() = runTest {
        val real = object : ChessEngine {
            var stops = 0
            override suspend fun start(settings: EngineSettings) {}
            override suspend fun stop() { stops++ }
            override suspend fun bestMove(game: ChessGame): Move = error("processo morreu")
            override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
        }
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = null), cachedDisk()), this)
        engine.start(MAIA_1500)
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, real.stops)
        engine.stop()
        assertEquals(2, real.stops)
    }

    // AC-JOG-18: rede truncada com o nome final. Depois de uma falha do motor real, confere-se o arquivo em segundo plano; o ruim é apagado e baixado de novo.
    private val sfKey = "stockfish/nn-84d89877f0d4" // o nome traz os 12 primeiros hex do sha256 do arquivo ("0123456789")
    private val sfPath = "v1/engines/stockfish/nn-84d89877f0d4.nnue"
    private val sfSettings = EngineSettings(kind = EngineKind.STOCKFISH)
    private fun sfManifest() =
        """{"version":1,"base":"https://x.test/","packs":{},"engines":{"$sfKey":{"path":"$sfPath","size":10,"sha256":"$GOOD_SHA"}}}"""
    private val goodBytes = "0123456789".encodeToByteArray()

    /** Real engine that only works when the net file on disk has the right size, like Stockfish reading a truncated nnue. */
    private class NetReadingEngine(val disk: FakeDisk, val path: String) : ChessEngine {
        var starts = 0; var moves = 0
        override suspend fun start(settings: EngineSettings) { starts++; if (disk.done[path]?.size != 10) error("nnue truncado") }
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame): Move { moves++; return game.legalMoves().first() }
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
    }

    private fun sfEngine(real: ChessEngine, light: ChessEngine, n: EngineNets, scope: kotlinx.coroutines.CoroutineScope) =
        OnDemandNetEngine(real, light, n, scope, keysFor = { listOf(sfKey) })

    @Test fun truncatedNetWithFinalNameIsDiscardedRedownloadedAndTheRealEngineTakesOver() = runTest {
        val disk = FakeDisk().also { it.done[sfPath] = ByteArray(4) }
        val source = FakeSource(manifest = sfManifest())
        val real = NetReadingEngine(disk, sfPath); val light = RecordingEngine("light")
        val engine = sfEngine(real, light, nets(source, disk), this)
        engine.start(sfSettings)
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves) // the basic engine answers right away
        advanceUntilIdle()
        assertTrue(goodBytes.contentEquals(disk.done[sfPath]), "file not replaced")
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, real.moves)
        assertEquals(1, light.moves)
    }

    @Test fun truncatedStockfishNetIsDiscardedEvenWithoutInternet() = runTest {
        val disk = FakeDisk().also { it.done[sfPath] = ByteArray(4) }
        val engine = sfEngine(NetReadingEngine(disk, sfPath), RecordingEngine("light"), nets(FakeSource(manifest = null), disk), this)
        engine.start(sfSettings)
        advanceUntilIdle()
        assertNull(disk.done[sfPath]) // the name proves it is corrupt; the retries (bounded) found no internet
    }

    @Test fun goodNetWhenTheEngineFailedForAnotherReasonIsKeptAndNotDownloaded() = runTest {
        val disk = FakeDisk().also { it.done[sfPath] = goodBytes }
        val source = FakeSource(manifest = sfManifest())
        val real = CountingEngine()
        val engine = sfEngine(real, RecordingEngine("light"), nets(source, disk), this)
        engine.start(sfSettings)
        repeat(3) { engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)) }
        advanceUntilIdle()
        assertTrue(goodBytes.contentEquals(disk.done[sfPath]))
        assertTrue(source.offsets.isEmpty(), "downloaded a good file again")
        assertEquals(1, real.starts)
        assertEquals(1, disk.finalHashes)
    }

    @Test fun netIsNotCheckedOnEveryStartOnlyAfterAFailure() = runTest {
        val disk = FakeDisk().also { it.done[sfPath] = goodBytes }
        val engine = sfEngine(RecordingEngine("real"), RecordingEngine("light"), nets(FakeSource(manifest = null), disk), this)
        engine.start(sfSettings); engine.start(sfSettings)
        advanceUntilIdle()
        assertEquals(0, disk.finalHashes)
    }

    @Test fun maiaFileThatCannotBeCheckedOfflineIsNotDeleted() = runTest {
        val disk = cachedDisk().also { it.done[MAIA_PATH] = ByteArray(4) } // may be corrupt, but nothing here proves it
        val real = CountingEngine()
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = null), disk), this)
        engine.start(MAIA_1500)
        advanceUntilIdle()
        assertNotNull(disk.done[MAIA_PATH])
    }

    @Test fun maiaFileThatDoesNotMatchTheManifestIsReplacedWhenOnline() = runTest {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = ByteArray(4) }
        val engine = OnDemandNetEngine(CountingEngine(), RecordingEngine("light"), nets(FakeSource(manifest = manifest()), disk), this)
        engine.start(MAIA_1500)
        advanceUntilIdle()
        assertTrue(goodBytes.contentEquals(disk.done[MAIA_PATH]))
    }

    private class GatedSource(private val json: String) : AssetSource {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var fetches = 0
        override suspend fun manifest(): String? { gate.await(); return json }
        override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean {
            fetches++; sink.begin(resumed = false); sink.write("0123456789".encodeToByteArray()); return true
        }
    }

    @Test fun theMoveDoesNotWaitForTheCheck() = runTest {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = ByteArray(4) }
        val source = GatedSource(manifest())
        val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(CountingEngine(), light, EngineNets(source, disk, { false }, { true }), this)
        engine.start(MAIA_1500)
        advanceUntilIdle() // the check is now stuck waiting for the manifest
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves)
        source.gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(goodBytes.contentEquals(disk.done[MAIA_PATH]))
    }

    // O analista usa as mesmas redes: a conferência e o novo download usam a trava do EngineNets, sem escrever juntos.
    @Test fun checkAndRedownloadHoldTheNetsLockSoTheAnalystWaitsAndDownloadsOnce() = runTest {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = ByteArray(4) }
        val source = GatedSource(manifest())
        val n = EngineNets(source, disk, { false }, { true })
        val check = async { n.discardCorrupt(listOf("maia/1500")) }
        advanceUntilIdle()
        val analyst = async { n.ensure(listOf("maia/1500")) }
        advanceUntilIdle()
        assertFalse(analyst.isCompleted)
        source.gate.complete(Unit)
        assertEquals(listOf("maia/1500"), check.await())
        assertEquals(NetResult.Ready, analyst.await())
        assertEquals(1, source.fetches)
    }

    // AC-JOG-18: motor real mudo (lc0 vivo que nunca responde), rede baixada por outro e Wi-Fi que volta.
    /** Engine whose process is alive but never answers; [stop] is what ends the wait, like killing the process. */
    private class MuteEngine(val disk: FakeDisk? = null, val path: String = "", val muteStart: Boolean = false, val muteMove: Boolean = false) : ChessEngine {
        var starts = 0; var stops = 0; var moves = 0
        private fun badFile() = disk != null && disk.done[path]?.size != 10
        override suspend fun start(settings: EngineSettings) { starts++; if (muteStart && (disk == null || badFile())) kotlinx.coroutines.awaitCancellation() }
        override suspend fun stop() { stops++ }
        override suspend fun bestMove(game: ChessGame): Move {
            if (muteMove || badFile()) kotlinx.coroutines.awaitCancellation()
            moves++; return game.legalMoves().first()
        }
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
    }

    private val shortRun = kotlin.time.Duration.parse("5s")
    private val startGame = ChessGame.fromFen(ChessGame.STARTING_FEN)

    @Test fun realEngineThatNeverStartsFallsBackAfterTheStartTimeout() = runTest(timeout = shortRun) {
        val real = MuteEngine(muteStart = true); val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), cachedDisk()), this)
        engine.start(MAIA_1500)
        assertEquals(OnDemandNetEngine.START_TIMEOUT_MS, currentTime)
        assertTrue(real.stops >= 1)
        engine.bestMove(startGame)
        assertEquals(1, light.moves)
    }

    @Test fun realEngineThatNeverAnswersTheMoveFallsBackAfterTheMoveTimeout() = runTest(timeout = shortRun) {
        val real = MuteEngine(muteMove = true); val light = RecordingEngine("light")
        val settings = MAIA_1500.copy(movetimeMs = 2_000)
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), cachedDisk()), this)
        engine.start(settings)
        val t0 = currentTime
        engine.bestMove(startGame)
        assertEquals(OnDemandNetEngine.MOVE_TIMEOUT_MS + 2_000, currentTime - t0)
        assertEquals(1, light.moves)
        assertTrue(real.stops >= 1)
        engine.bestMove(startGame) // not retried and not waited for again
        assertEquals(OnDemandNetEngine.MOVE_TIMEOUT_MS + 2_000, currentTime - t0)
        assertEquals(2, light.moves)
    }

    @Test fun muteMaiaWithBadFileAndInternetIsDiscardedRedownloadedAndTheRealEngineTakesOver() = runTest(timeout = shortRun) {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = ByteArray(4) }
        val real = MuteEngine(disk, MAIA_PATH, muteStart = true); val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = manifest()), disk), this)
        engine.start(MAIA_1500)
        engine.bestMove(startGame)
        assertEquals(1, light.moves)
        advanceUntilIdle()
        assertTrue(goodBytes.contentEquals(disk.done[MAIA_PATH]))
        engine.bestMove(startGame)
        assertEquals(1, real.moves)
    }

    @Test fun muteMaiaWithoutInternetKeepsTheFileAndTheLightEnginePlays() = runTest(timeout = shortRun) {
        val disk = FakeDisk().also { it.done[MAIA_PATH] = ByteArray(4) }
        val real = MuteEngine(disk, MAIA_PATH, muteStart = true); val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), disk), this)
        engine.start(MAIA_1500)
        engine.bestMove(startGame)
        advanceUntilIdle()
        assertNotNull(disk.done[MAIA_PATH])
        assertEquals(1, light.moves)
    }

    @Test fun muteMaiaWithGoodFileDeletesNothingAndIsNotRestartedPerMove() = runTest(timeout = shortRun) {
        val disk = cachedDisk()
        val source = FakeSource(manifest = manifest())
        val real = MuteEngine(muteStart = true); val light = RecordingEngine("light")
        val engine = OnDemandNetEngine(real, light, nets(source, disk), this)
        engine.start(MAIA_1500)
        repeat(3) { engine.bestMove(startGame) }
        advanceUntilIdle()
        assertTrue(goodBytes.contentEquals(disk.done[MAIA_PATH]))
        assertTrue(source.offsets.isEmpty())
        assertEquals(1, real.starts)
        assertEquals(3, light.moves)
    }

    @Test fun netDownloadedByAnotherLetsTheRealEngineTakeOverAndClearsTheNotice() = runTest(timeout = shortRun) {
        val disk = FakeDisk().also { it.done[sfPath] = ByteArray(4) }
        val real = NetReadingEngine(disk, sfPath); val light = RecordingEngine("light")
        val messages = mutableListOf<String>()
        val engine = sfEngine(real, light, nets(FakeSource(manifest = null), disk), this)
        engine.setStatusListener { messages += it }
        engine.start(sfSettings)
        advanceUntilIdle() // truncated file deleted, no internet: retries end in OFFLINE
        assertNull(disk.done[sfPath])
        assertEquals(OnDemandNetEngine.OFFLINE, messages.last())
        disk.done[sfPath] = goodBytes // the analyst downloaded it when the internet came back
        engine.bestMove(startGame)
        assertEquals(1, real.moves)
        assertEquals(OnDemandNetEngine.READY, messages.last())
    }

    @Test fun missingNetAfterNoWifiIsRetriedOnTheNextMoveWithoutBlockingOrDoubleDownload() = runTest(timeout = shortRun) {
        var onWifi = false
        val source = FakeSource(manifest = manifest())
        val real = RecordingEngine("real"); val light = RecordingEngine("light")
        val messages = mutableListOf<String>()
        val engine = OnDemandNetEngine(real, light, EngineNets(source, FakeDisk(), { true }, { onWifi }), this)
        engine.setStatusListener { messages += it }
        engine.start(MAIA_1500)
        advanceUntilIdle()
        assertEquals(OnDemandNetEngine.WAITING_WIFI, messages.last())
        engine.bestMove(startGame); advanceUntilIdle() // still no Wi-Fi: no download, notice not repeated
        assertEquals(1, messages.count { it == OnDemandNetEngine.WAITING_WIFI })
        onWifi = true
        engine.bestMove(startGame); engine.bestMove(startGame) // the move does not wait; two moves do not start two downloads
        assertEquals(3, light.moves)
        advanceUntilIdle()
        assertEquals(1, source.offsets.size)
        engine.bestMove(startGame)
        assertEquals(1, real.moves)
        assertEquals(OnDemandNetEngine.READY, messages.last())
    }

    @Test fun leavingTheGameWithAMuteEngineDoesNotHangAndIsNotAnEngineFailure() = runTest(timeout = shortRun) {
        val real = MuteEngine(muteMove = true)
        val logs = mutableListOf<String>()
        val engine = OnDemandNetEngine(real, RecordingEngine("light"), nets(FakeSource(manifest = null), cachedDisk()), this, log = { logs += it })
        engine.start(MAIA_1500)
        val move = launch { engine.bestMove(startGame) }
        runCurrent()
        move.cancelAndJoin()
        assertTrue(move.isCancelled)
        assertTrue(logs.none { "falhou" in it }, logs.toString())
        engine.stop()
        advanceUntilIdle()
        assertTrue(real.stops >= 1)
    }

    // AC-JOG-19: parar o motor com o lance pendente solta quem espera na hora (sem esperar os 30 s) e não é falha do motor real.
    @Test fun stopWhileAMuteMoveIsPendingReleasesTheCallerAtOnceAndIsNotAFailure() = runTest(timeout = shortRun) {
        val real = MuteEngine(muteMove = true); val light = RecordingEngine("light")
        val logs = mutableListOf<String>()
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), cachedDisk()), this, log = { logs += it })
        engine.start(MAIA_1500)
        var outcome: Throwable? = null
        val move = launch { try { engine.bestMove(startGame) } catch (e: Throwable) { outcome = e } }
        runCurrent()
        engine.stop()
        runCurrent()
        assertTrue(move.isCompleted, "quem esperava o lance continuou preso")
        assertTrue(outcome is EngineStoppedException, "devia sair parado, saiu $outcome")
        assertEquals(0, currentTime, "esperou o relógio de 30 s")
        assertEquals(0, light.moves, "o motor básico não joga por quem saiu")
        assertTrue(logs.none { "falhou" in it }, logs.toString())
        advanceUntilIdle()
        assertTrue(logs.none { "falhou" in it }, "o limite de 30 s não pode registrar falha depois da saída: $logs")
    }

    @Test fun stopWhileTheRealEngineIsStartingLeavesNothingRunningAndNothingFallsBack() = runTest(timeout = shortRun) {
        val real = MuteEngine(muteStart = true); val light = RecordingEngine("light")
        val logs = mutableListOf<String>()
        val engine = OnDemandNetEngine(real, light, nets(FakeSource(manifest = null), cachedDisk()), this, log = { logs += it })
        val start = launch { engine.start(MAIA_1500) }
        runCurrent()
        engine.stop()
        runCurrent()
        assertTrue(start.isCompleted)
        assertEquals(0, currentTime)
        assertEquals(0, light.started, "o motor básico não inicia por quem saiu")
        assertTrue(logs.none { "não iniciou" in it || "falhou" in it }, logs.toString())
    }
}
