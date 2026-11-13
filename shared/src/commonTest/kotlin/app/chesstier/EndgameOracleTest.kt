package app.chesstier

import app.chesstier.endgame.CachedEndgameOracle
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.endgame.EndgameVerdict
import app.chesstier.endgame.LichessTablebaseOracle
import app.chesstier.endgame.NoEndgameOracle
import app.chesstier.endgame.TablebaseSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Fake network: answers each URL from a map, records the calls, never touches the real network. */
private class FakeTablebaseSource(
    private val answers: Map<String, String?> = emptyMap(),
    private val default: String? = null,
    private val latencyMs: Long = 0,
    private val failure: Exception? = null,
) : TablebaseSource {
    val urls = mutableListOf<String>()

    override suspend fun fetchText(url: String): String? {
        urls += url
        if (latencyMs > 0) delay(latencyMs)
        failure?.let { throw it }
        return if (url in answers) answers[url] else default
    }
}

class EndgameOracleTest {
    private val kpkFen = "8/8/8/8/4k3/8/4P3/4K3 w - - 0 1"
    private val kpkUrl = "https://tablebase.lichess.ovh/standard?fen=8/8/8/8/4k3/8/4P3/4K3_w_-_-_0_1"

    private fun oracle(source: TablebaseSource, timeoutMs: Long = 3_000) = LichessTablebaseOracle(source, timeoutMs = timeoutMs)

    private fun answer(category: String, dtz: Int? = null) =
        """{"checkmate":false,"stalemate":false,"category":"$category","dtz":${dtz ?: "null"},"moves":[{"uci":"e2e3"}]}"""

    @Test fun aWinForTheSideToMoveComesBackAsAWinWithItsDistance() = runTest {
        val source = FakeTablebaseSource(default = answer("win", 7))
        assertEquals(EndgameVerdict(EndgameOutcome.WIN, 7), oracle(source).probe(kpkFen))
        assertEquals(listOf(kpkUrl), source.urls)
    }

    @Test fun aDrawAndALossAreMappedToo() = runTest {
        assertEquals(EndgameOutcome.DRAW, oracle(FakeTablebaseSource(default = answer("draw", 0))).probe(kpkFen)?.outcome)
        assertEquals(EndgameOutcome.LOSS, oracle(FakeTablebaseSource(default = answer("loss", -3))).probe(kpkFen)?.outcome)
    }

    @Test fun aWinOrLossThatTheFiftyMoveRuleCancelsIsADraw() = runTest {
        assertEquals(EndgameOutcome.DRAW, oracle(FakeTablebaseSource(default = answer("cursed-win", 120))).probe(kpkFen)?.outcome)
        assertEquals(EndgameOutcome.DRAW, oracle(FakeTablebaseSource(default = answer("blessed-loss", -120))).probe(kpkFen)?.outcome)
    }

    @Test fun noNetworkMeansNullSoTheTutorFallsBackToTheEngine() = runTest {
        assertNull(oracle(FakeTablebaseSource(default = null)).probe(kpkFen))
        assertNull(oracle(FakeTablebaseSource(failure = IllegalStateException("offline"))).probe(kpkFen))
    }

    @Test fun invalidResponsesAreRejectedAtTheBoundary() = runTest {
        for (body in listOf("", "not json", "[]", "{}", """{"category":"banana"}""", """{"category":42}""", """{"category":"unknown"}""", """{"category":"maybe-win"}""")) {
            assertNull(oracle(FakeTablebaseSource(default = body)).probe(kpkFen), "body: $body")
        }
    }

    @Test fun aSlowAnswerIsGivenUpOnAfterTheTimeout() = runTest {
        val slow = FakeTablebaseSource(default = answer("win"), latencyMs = 5_000)
        assertNull(oracle(slow, timeoutMs = 3_000).probe(kpkFen))
        assertEquals(EndgameOutcome.WIN, oracle(slow, timeoutMs = 10_000).probe(kpkFen)?.outcome)
    }

    @Test fun positionsTheTablebaseDoesNotCoverAreNeverSentToTheNetwork() = runTest {
        val source = FakeTablebaseSource(default = answer("win"))
        val tooMany = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val eightPieces = "8/8/8/8/1k6/3p4/PP1P4/K1R1R3 w - - 0 1"
        val withCastling = "4k3/8/8/8/8/8/8/R3K3 w Q - 0 1"
        for (fen in listOf(tooMany, eightPieces, withCastling, "", "garbage", "8/8/8/8 w")) {
            assertNull(oracle(source).probe(fen), "fen: $fen")
        }
        assertEquals(emptyList(), source.urls)
    }

    @Test fun sevenPiecesIsTheLimit() = runTest {
        val source = FakeTablebaseSource(default = answer("draw"))
        assertEquals(EndgameOutcome.DRAW, oracle(source).probe("8/8/8/8/1k6/3p4/PP1P4/K1R5 w - - 0 1")?.outcome) // 7 pieces
    }

    @Test fun theNoOracleAlwaysSaysItDoesNotKnow() = runTest {
        assertNull(NoEndgameOracle.probe(kpkFen))
    }

    @Test fun theCacheAnswersARepeatedPositionWithoutAskingAgain() = runTest {
        val source = FakeTablebaseSource(default = answer("win", 5))
        val cached = CachedEndgameOracle(oracle(source))
        val first = cached.probe(kpkFen)
        val again = cached.probe("8/8/8/8/4k3/8/4P3/4K3 w - - 9 40") // same position, other move counters
        assertEquals(first, again)
        assertEquals(1, source.urls.size)
    }

    @Test fun aFailureIsNotCachedSoTheNextTryCanSucceed() = runTest {
        var online = false
        val flaky = object : EndgameOracle {
            override suspend fun probe(fen: String) = if (online) EndgameVerdict(EndgameOutcome.DRAW) else null
        }
        val cached = CachedEndgameOracle(flaky)
        assertNull(cached.probe(kpkFen))
        online = true
        assertEquals(EndgameOutcome.DRAW, cached.probe(kpkFen)?.outcome)
    }

    @Test fun theCacheForgetsTheOldestPositionWhenFull() = runTest {
        var asked = 0
        val counting = object : EndgameOracle {
            override suspend fun probe(fen: String): EndgameVerdict { asked++; return EndgameVerdict(EndgameOutcome.WIN) }
        }
        val cached = CachedEndgameOracle(counting, capacity = 2)
        val fens = listOf("8/8/8/8/4k3/8/4P3/4K3 w - -", "8/8/8/8/4k3/8/3P4/4K3 w - -", "8/8/8/8/4k3/8/2P5/4K3 w - -")
        fens.forEach { cached.probe(it) }
        cached.probe(fens[2])
        assertEquals(3, asked)
        cached.probe(fens[0])
        assertEquals(4, asked)
    }
}
