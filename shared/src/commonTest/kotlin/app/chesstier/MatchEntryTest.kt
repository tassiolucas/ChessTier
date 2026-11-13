package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class MatchEntryEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Entering the match through a challenge or proof must leave a playable game, without the menu. */
class MatchEntryTest {
    private suspend fun facade(): TrainingFacade {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(
            JourneyProgress(listOf<FloorProgress>(FloorProgress.ChallengeOpen(4)) + List(Roster.FLOORS - 1) { FloorProgress.Locked }),
        )
        return TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = MatchEntryEngine("f7f6", "g7g5"), progress = repo)
            .also {
                it.initialize()
                it.setPlayerElo(512)
            }
    }

    @Test
    fun challengeGameStartsOnEntryAndUserMoveIsAccepted() = runTest {
        val facade = facade()
        facade.beginChallenge(1)
        facade.restoreLastSession()
        facade.startMarkedGame(Roster.forFloor(1)?.id)
        assertTrue(facade.gameActive.value)
        facade.simulateUci("e2e4")
        assertTrue(facade.moves.value.isNotEmpty())
    }

    @Test
    fun challengeStillSettlesTheBadgeAfterTheAutoStartedGame() = runTest {
        val facade = facade()
        facade.beginChallenge(1)
        facade.startMarkedGame(null)
        listOf("e2e4", "d2d4", "d1h5").forEach { facade.simulateUci(it) }
        assertNotNull(facade.badgeEarned.value)
    }

    @Test
    fun proofGameStartsOnEntryAndKeepsItsMark() = runTest {
        val facade = facade()
        facade.beginProof("sarah")
        facade.startMarkedGame("sarah")
        assertTrue(facade.gameActive.value)
        assertTrue(facade.hasPendingMatchMark)
    }

    @Test
    fun withoutMarkNoGameStarts() = runTest {
        val facade = facade()
        facade.startMarkedGame(null)
        assertFalse(facade.gameActive.value)
    }

    @Test
    fun aRunningGameIsNotRestarted() = runTest {
        val facade = facade()
        facade.beginChallenge(1)
        facade.startMarkedGame(null)
        facade.simulateUci("e2e4")
        val before = facade.moves.value
        facade.startMarkedGame(null)
        assertTrue(facade.moves.value == before)
    }
}
