package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.Destination
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** #844 (AC-TUT-12, AC-VOZ-16): o cartão do tutor do andar abre o banner na 1ª visita, com ou sem Dev Mode; "apresentado" é estado próprio. */
class FloorTutorEntryFacadeTest {
    private fun facade() = TrainingFacade(board = MockChessnutBoard(), random = Random(1))

    @Test fun `AC-TUT-12 first visit opens the banner`() = runTest {
        val f = facade().also { it.initialize() }
        assertEquals(Destination.Intro("raffi", startsLessons = true), f.floorTutorEntry("raffi"))
    }

    @Test fun `AC-TUT-12 Dev Mode released progress does not count as presented`() = runTest {
        val f = facade().also { it.initialize(); it.confirmDevMode() }
        assertEquals(Destination.Intro("raffi", startsLessons = true), f.floorTutorEntry("raffi"))
    }

    @Test fun `AC-TUT-12 after the banner the card opens the lessons, also in Dev Mode`() = runTest {
        val f = facade().also { it.initialize(); it.confirmDevMode(); it.markIntroVideoSeen("raffi") }
        assertEquals(Destination.TutorTrail("raffi"), f.floorTutorEntry("raffi"))
    }
}
