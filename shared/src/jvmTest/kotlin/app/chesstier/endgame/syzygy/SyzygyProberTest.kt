package app.chesstier.endgame.syzygy

import app.chesstier.endgame.EndgameOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SyzygyProberTest {
    private fun resource(name: String): ByteArray? =
        javaClass.getResourceAsStream("/syzygy/$name")?.use { it.readBytes() }

    private val prober = SyzygyProber { resource(it) }

    /** `positions.txt`: `fen|category`, categories captured from the Lichess tablebase API (2026-11-16). */
    private val expected = checkNotNull(resource("positions.txt")).decodeToString().lines().filter { it.isNotBlank() }
        .map { it.substringBefore('|') to it.substringAfter('|') }

    private fun outcomeOf(category: String) = when (category) {
        "win" -> EndgameOutcome.WIN
        "loss" -> EndgameOutcome.LOSS
        else -> EndgameOutcome.DRAW
    }

    @Test
    fun matchesTheLichessVerdictForEveryCapturedPosition() = runTest {
        val wrong = expected.filter { (fen, category) -> prober.probe(fen)?.outcome != outcomeOf(category) }
        assertEquals(emptyList(), wrong.map { it.first }, "positions that disagree with the tablebase")
        assertEquals(96, expected.size)
    }

    @Test
    fun answersNothingWhenThePackIsNotOnDisk() = runTest {
        assertNull(SyzygyProber { null }.probe("8/8/8/4k3/8/8/4K3/R7 w - - 0 1"))
    }

    @Test
    fun answersNothingForMaterialWithoutATable() = runTest {
        assertNull(prober.probe("8/8/8/4k3/8/8/4K3/RB6 w - - 0 1"))
    }
}
