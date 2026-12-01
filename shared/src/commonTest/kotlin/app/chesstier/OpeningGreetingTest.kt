package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.OpeningLines
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #438: the introduction happens once per tutor; later games open with a drawn line. Sarah is already presented in the lessons here (AC-VOZ-15). */
class OpeningGreetingTest {
    private suspend fun facade(repo: InMemoryProgressRepository, seed: Int) =
        TrainingFacade(random = Random(seed), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = repo)
            .also { it.initialize() }

    private fun TrainingFacade.said(text: String) = coachFeed.value.any { text in it }

    @Test
    fun introOnlyOnceThenOpeningLinesAndNeverTheSameTwice() = runTest {
        val repo = InMemoryProgressRepository().also { it.saveProfile(PlayerProfile(coachId = "sarah")); it.markIntroVideoSeen("sarah") }
        val first = facade(repo, 1)
        assertTrue(first.said("Prazer em te conhecer"))
        first.startGame(PlayerColor.WHITE)
        assertTrue(OpeningLines.forTutor("sarah").none { first.said(it) }, "first game: the introduction is the opening")

        var last: String? = null
        repeat(6) { n ->
            val next = facade(repo, n) // app restart
            assertTrue(!next.said("Prazer em te conhecer"), "intro never again")
            next.startGame(PlayerColor.WHITE)
            val line = OpeningLines.forTutor("sarah").single { next.said(it) }
            assertTrue(line != last, "repeated $line")
            last = line
        }
    }

    @Test
    fun existingPlayersAreNotIntroducedAgain() = runTest {
        val repo = InMemoryProgressRepository().also { it.saveProfile(PlayerProfile(coachId = "sarah", gamesPlayed = 5)); it.markIntroVideoSeen("sarah") }
        assertTrue(!facade(repo, 1).said("Prazer em te conhecer"))
        assertEquals(true, repo.tutorGreeted("sarah"))
    }

    @Test
    fun openingLineLeavesTheBubbleAfterTheFirstMove() = runTest {
        val repo = InMemoryProgressRepository().also { it.saveProfile(PlayerProfile(coachId = "sarah", gamesPlayed = 5)); it.markTutorGreeted("sarah"); it.markIntroVideoSeen("sarah") }
        val board = MockChessnutBoard()
        val f = TrainingFacade(random = Random(3), board = board, analyst = MaterialAnalysisEngine(1), progress = repo).also { it.initialize() }
        f.startGame(PlayerColor.WHITE)
        assertTrue(OpeningLines.forTutor("sarah").any { f.said(it) }, "abertura no balão")
        board.applyUciMove("e2e4")
        kotlinx.coroutines.delay(300)
        assertTrue(OpeningLines.forTutor("sarah").none { f.coachFeed.value.firstOrNull() == it }, "o convite sai depois do lance")
    }
}
