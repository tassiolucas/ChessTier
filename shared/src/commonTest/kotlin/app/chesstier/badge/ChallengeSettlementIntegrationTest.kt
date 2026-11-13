package app.chesstier.badge

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class ScriptedEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Replies like [ScriptedEngine] but never finishes analysing: game_over keeps waiting for the analysis. */
private class SlowAnalysisEngine(vararg replies: String) : ChessEngine {
    private val scripted = ScriptedEngine(*replies)
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = scripted.bestMove(game)
    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = kotlinx.coroutines.awaitCancellation()
}

/** End to end through the facade: game_over -> settleChallenge -> badgeEarned. */
class ChallengeSettlementIntegrationTest {
    private val openFloor1 = JourneyProgress(
        listOf<FloorProgress>(FloorProgress.ChallengeOpen(4)) + List(Roster.FLOORS - 1) { FloorProgress.Locked },
    )

    private suspend fun facade(engine: ChessEngine): TrainingFacade {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(openFloor1)
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = engine, progress = repo)
        facade.setTeachMode(TeachMode.NEVER)
        facade.initialize()
        facade.setPlayerElo(512)
        return facade
    }

    /** White wins by Qh5# after 1.e4 f6 2.d4 g5. */
    private suspend fun TrainingFacade.playUserWin() {
        startGame(PlayerColor.WHITE)
        simulateUci("e2e4")
        simulateUci("d2d4")
        simulateUci("d1h5")
    }

    @Test
    fun winningTheChallengeOfAnOpenFloorEarnsTheBadgeAndPersistsTheJourney() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginChallenge(1)
        facade.playUserWin()
        assertEquals("1-0", facade.gameOver.value?.result)
        val badge = assertNotNull(facade.badgeEarned.value)
        assertEquals(1, badge.floor)
        assertEquals(FloorProgress.Won, facade.journey.value.floor(1))
        assertEquals(badge.newElo, facade.profile.value.estimatedRating)
        assertTrue(badge.eloDelta > 0, "badge=$badge")
        facade.dismissBadgeEarned()
        assertNull(facade.badgeEarned.value)
    }

    @Test
    fun badgeEloDeltaEqualsTheRealRatingChange() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginChallenge(1)
        facade.playUserWin()
        val badge = assertNotNull(facade.badgeEarned.value)
        assertEquals(512 + badge.eloDelta, badge.newElo)
    }

    @Test
    fun challengeStartedFromTheHomeShortcutIsSettled() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginCurrentChallenge()
        facade.playUserWin()
        assertEquals(1, assertNotNull(facade.badgeEarned.value).floor)
        assertEquals(FloorProgress.Won, facade.journey.value.floor(1))
    }

    @Test
    fun profileRatingEqualsTheBadgeRatingAfterAChallenge() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginChallenge(1)
        facade.playUserWin()
        assertEquals(assertNotNull(facade.badgeEarned.value).newElo, facade.profile.value.estimatedRating)
    }

    @Test
    fun aFreeGameNeverTouchesTheJourneyOrTheRating() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginChallenge(null)
        facade.playUserWin()
        assertNull(facade.badgeEarned.value)
        assertEquals(openFloor1, facade.journey.value)
    }

    @Test
    fun theChallengeIsConsumedByTheGameSoARematchEarnsNoSecondBadge() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5", "f7f6", "g7g5"))
        facade.beginChallenge(1)
        facade.playUserWin()
        assertNotNull(facade.badgeEarned.value)
        facade.dismissBadgeEarned()
        facade.beginChallenge(1)
        facade.playUserWin()
        assertNull(facade.badgeEarned.value, "floor already Won")
        assertEquals(FloorProgress.Won, facade.journey.value.floor(1))
    }

    @Test
    fun homeShortcutOnAFloorStillInTrainingGivesNoBadgeAndKeepsTheJourney() = runTest {
        val training = JourneyProgress(
            listOf<FloorProgress>(FloorProgress.Training(1)) + List(Roster.FLOORS - 1) { FloorProgress.Locked },
        )
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(training)
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = ScriptedEngine("f7f6", "g7g5"), progress = repo)
        facade.setTeachMode(TeachMode.NEVER)
        facade.initialize()
        facade.beginCurrentChallenge()
        facade.playUserWin()
        assertNull(facade.badgeEarned.value)
        assertEquals(training, facade.journey.value)
    }

    @Test
    fun leavingTheMatchWithoutPlayingDropsTheChallengeMark() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginChallenge(1)
        facade.leaveMatch()
        facade.playUserWin()
        assertNull(facade.badgeEarned.value, "a later free game must not settle the abandoned challenge")
        assertEquals(openFloor1, facade.journey.value)
    }

    @Test
    fun leavingTheMatchWhileAGameRunsKeepsTheChallengeMark() = runTest {
        val facade = facade(ScriptedEngine("f7f6", "g7g5"))
        facade.beginChallenge(1)
        facade.startGame(PlayerColor.WHITE)
        facade.leaveMatch()
        facade.simulateUci("e2e4")
        facade.simulateUci("d2d4")
        facade.simulateUci("d1h5")
        assertEquals(1, assertNotNull(facade.badgeEarned.value).floor)
    }

    @Test
    fun leavingTheMatchDuringTheGameOverAnalysisStillSettlesTheChallenge() = runTest {
        val facade = facade(SlowAnalysisEngine("f7f6", "g7g5"))
        facade.beginChallenge(1)
        val playing = launch { facade.playUserWin() }
        runCurrent()
        assertTrue(facade.gameOver.value != null, "game over reached, analysis still pending")
        facade.leaveMatch()
        playing.join()
        assertEquals(1, assertNotNull(facade.badgeEarned.value).floor)
        assertEquals(FloorProgress.Won, facade.journey.value.floor(1))
    }
}
