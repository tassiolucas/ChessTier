package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Bug #242: no clock may run while the follow-on / take-back choice is open; it resumes where it stopped. */
class TeachingClockFreezeTest {
    private fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d7d5", "c8g4"),
        analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
    )

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(15_000) { block() } }

    private fun TrainingFacade.clocks() =
        PlayerColor.entries.map { assertNotNull(remainingMs(it)) }

    /** 1.e4 d5 2.Qg4?? opens the teaching moment; [block] runs while it is open. */
    private suspend fun withOpenMoment(choice: TeachingChoice, block: suspend (TrainingFacade) -> Unit) {
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            val play = async(Dispatchers.Default) { f.simulateUci("d1g4") }
            real { f.teaching.first { it != null } }
            block(f)
            f.resolveTeaching(choice)
            real { play.await() }
        }
    }

    @Test
    fun noClockRunsWhileTheChoiceIsOpen() = runTest {
        withOpenMoment(TeachingChoice.CONTINUE) { f ->
            val frozen = f.clocks()
            real { delay(300) }
            assertEquals(frozen, f.clocks(), "a clock kept running during the teaching moment")
        }
    }

    @Test
    fun clockResumesFromWhereItStoppedAfterTakeBack() = runTest {
        var frozen = emptyList<Long>()
        val f = facade()
        coroutineScope {
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4")
            val play = async(Dispatchers.Default) { f.simulateUci("d1g4") }
            real { f.teaching.first { it != null } }
            frozen = f.clocks()
            real { delay(300) }
            f.resolveTeaching(TeachingChoice.TAKEBACK)
            real { play.await() }
        }
        val white = assertNotNull(f.remainingMs(PlayerColor.WHITE))
        assertTrue(white <= frozen[0], "white's clock must not go back up: $white > ${frozen[0]}")
        assertTrue(frozen[0] - white < 250, "the 300 ms of the choice were charged to white: ${frozen[0] - white}")
        real { delay(200) }
        assertTrue(assertNotNull(f.remainingMs(PlayerColor.WHITE)) < white, "white's clock did not resume")
    }
}
