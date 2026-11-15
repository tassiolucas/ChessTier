package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.journey.BoardLook
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.navigation.Destination
import app.chesstier.lessons.TutorLessons
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Second slice of #255: resigning, the chosen board in matches, and the board picker destination. */
class LessonExamTest {
    private val sarah = Roster.byId("sarah")!!

    private suspend fun facade(store: InMemoryKeyValueStore = InMemoryKeyValueStore()) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(),
        progress = LocalProgressRepository(InMemoryKeyValueStore()),
        boardStore = store,
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    @Test
    fun resigningLosesAsWhite() = runTest {
        val facade = facade()
        facade.startGame(PlayerColor.WHITE)
        facade.resign()
        assertEquals("0-1", facade.gameOver.value?.result)
        assertEquals("desistência", facade.gameOver.value?.reason)
    }

    @Test
    fun resigningLosesAsBlack() = runTest {
        val facade = facade()
        facade.startGame(PlayerColor.BLACK)
        facade.resign()
        assertEquals("1-0", facade.gameOver.value?.result)
    }

    @Test
    fun resigningATrailMatchLeavesTheStopOpen() = runTest {
        val facade = facade()
        facade.beginTrailMatch(TutorLessons.SARAH.lessons.first { it.kind !is app.chesstier.lessons.LessonFormat.Puzzles })
        facade.startMarkedGame(null)
        facade.resign()
        assertEquals(0, facade.trailProgress().completed)
    }

    @Test
    fun resigningWithoutAGameDoesNothing() = runTest {
        val facade = facade()
        facade.resign()
        assertNull(facade.gameOver.value)
    }

    @Test
    fun residentMatchUsesTheChosenBoard() = runTest {
        val facade = facade()
        facade.boardPreference.select(CommonBoardSet.FIRI)
        assertEquals(BoardLook.Common(CommonBoardSet.FIRI), facade.boardLookFor(sarah))
    }

    @Test
    fun chosenBoardSurvivesANewFacadeOnTheSameStore() = runTest {
        val store = InMemoryKeyValueStore()
        facade(store).boardPreference.select(CommonBoardSet.KIWEN)
        assertEquals(CommonBoardSet.KIWEN, facade(store).boardPreference.selected)
    }

    @Test
    fun bossChallengeKeepsTheBossBoard() = runTest {
        val facade = facade()
        facade.boardPreference.select(CommonBoardSet.FIRI)
        facade.beginChallenge(sarah.floor)
        assertEquals(BoardLook.OfOpponent(OpponentBoards.forOpponent(sarah)), facade.boardLookFor(sarah))
    }

    @Test
    fun boardPickerDestinationSurvivesSavedState() {
        assertEquals(Destination.BoardPicker, Destination.fromKey(Destination.BoardPicker.key))
    }
}

class CommonBoardsTest {
    @Test
    fun everyCommonSetHasItsOwnSquares() {
        val skins = CommonBoardSet.entries.map { app.chesstier.journey.CommonBoards.of(it).skin }
        assertEquals(CommonBoardSet.entries.size, skins.toSet().size)
    }
}
