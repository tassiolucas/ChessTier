package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.journey.BoardLook
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** #288: the exam match (challenge mark) wears the tutor's board; lessons, proof and free play wear the player's. */
class ExamBoardLookTest {
    private val sarah = Roster.byId("sarah")!!
    private val tutor = BoardLook.OfOpponent(OpponentBoards.forOpponent(sarah))
    private val players = BoardLook.Common(CommonBoardSet.FIRI)

    private suspend fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(),
        progress = LocalProgressRepository(InMemoryKeyValueStore()),
        boardStore = InMemoryKeyValueStore(),
    ).also {
        it.setTeachMode(TeachMode.NEVER); it.initialize()
        it.boardPreference.select(CommonBoardSet.FIRI)
    }

    @Test
    fun withoutAMarkTheLessonUsesThePlayersBoard() = runTest {
        assertEquals(players, facade().boardLookFor(sarah))
    }

    @Test
    fun examChallengeUsesTheTutorsBoard() = runTest {
        val facade = facade()
        facade.beginChallenge(sarah.floor)
        assertEquals(tutor, facade.boardLookFor(sarah))
    }

    @Test
    fun lessonProofUsesThePlayersBoard() = runTest {
        val facade = facade()
        facade.beginProof("sarah")
        assertEquals(players, facade.boardLookFor(sarah))
    }

    @Test
    fun proofAfterTheExamDropsTheTutorsBoard() = runTest {
        val facade = facade()
        facade.beginChallenge(sarah.floor)
        facade.beginProof("sarah")
        assertEquals(players, facade.boardLookFor(sarah))
    }

    @Test
    fun leavingTheExamUnplayedGivesTheBoardBack() = runTest {
        val facade = facade()
        facade.beginChallenge(sarah.floor)
        facade.leaveMatch()
        assertEquals(players, facade.boardLookFor(sarah))
    }

    @Test
    fun examMarkSurvivesStartingTheGame() = runTest {
        val facade = facade()
        facade.beginChallenge(sarah.floor)
        facade.startMarkedGame("sarah")
        assertEquals(tutor, facade.boardLookFor(sarah))
    }
}
