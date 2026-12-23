package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chest.ChestTrigger
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engagement.StepKind
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.platform.TimeSource
import app.chesstier.engagement.UtcOffset
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class ChestEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** AC-TRE-31 (#977): the three moments that open the chest, through the real facade. */
class ChestFacadeTest {
    private val now = 20_441 * 86_400_000L
    private suspend fun facade(dev: Boolean = false, store: InMemoryKeyValueStore = InMemoryKeyValueStore()) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(11), boardStore = store, time = TimeSource { now }, utcOffset = UtcOffset { 0L },
    ).also { it.initialize(); if (dev) { it.onDevShake(); it.confirmDevMode() } }

    @Test fun ac_tre_31_closing_the_workout_opens_one_chest_and_only_once_a_day() = runTest {
        val f = facade()
        f.engagement.startWorkout(f.todayPlan("d").copy(reviewId = null, floorRef = null))
        assertNull(f.chestOpening.value)
        f.engagement.stepDone(StepKind.PUZZLE)
        assertEquals(ChestTrigger.WORKOUT, f.chestOpening.value?.trigger)
        f.dismissChest(); assertNull(f.chestOpening.value)
        f.engagement.stepDone(StepKind.PUZZLE)
        assertNull(f.chestOpening.value, "the same day gave a second chest")
    }

    @Test fun ac_tre_31_the_first_time_a_lesson_reaches_three_stars_opens_a_chest_and_never_again() = runTest {
        val f = facade()
        f.recordStars("sarah", 1, 2)
        assertNull(f.chestOpening.value, "2 stars opened a chest")
        f.recordStars("sarah", 1, 3)
        assertEquals(ChestTrigger.THREE_STARS, f.chestOpening.value?.trigger)
        f.dismissChest()
        f.recordStars("sarah", 1, 3)
        assertNull(f.chestOpening.value, "three stars again on the same lesson opened another chest")
        f.recordStars("sarah", 2, 3)
        assertEquals(ChestTrigger.THREE_STARS, f.chestOpening.value?.trigger) // another lesson counts
    }

    @Test fun ac_tre_31_winning_the_floor_exam_opens_a_chest() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(JourneyProgress(listOf<FloorProgress>(FloorProgress.ChallengeOpen(4)) + List(Roster.FLOORS - 1) { FloorProgress.Locked }))
        val f = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = ChestEngine("f7f6", "g7g5"), progress = repo)
            .also { it.initialize(); it.setPlayerElo(512) }
        f.beginChallenge(1)
        f.startMarkedGame(null)
        assertNull(f.chestOpening.value)
        listOf("e2e4", "d2d4", "d1h5").forEach { f.simulateUci(it) }
        assertNotNull(f.badgeEarned.value)
        assertEquals(ChestTrigger.EXAM, f.chestOpening.value?.trigger)
    }

    @Test fun ac_tre_31_a_repeated_item_pays_xp_and_a_new_one_is_marked_new() = runTest {
        val f = facade()
        f.recordStars("sarah", 1, 3)
        val first = checkNotNull(f.chestOpening.value)
        assertTrue(!first.duplicate && first.item.id in f.chests.fresh.value)
        assertEquals(0L, f.xp.total.value) // a new item pays no xp
        var repeated: app.chesstier.chest.ChestOpening? = null
        var n = 10
        while (repeated == null && n < 400) { // the catalog is small: a repeat comes soon
            f.dismissChest(); val before = f.xp.total.value
            f.recordStars("sarah", n++, 3)
            f.chestOpening.value?.takeIf { it.duplicate }?.let { repeated = it; assertEquals(before + it.item.rarity.duplicateXp, f.xp.total.value) }
        }
        assertNotNull(repeated, "no repeat in 400 chests")
    }

    @Test fun ac_tre_31_dev_mode_opens_no_chest() = runTest {
        val f = facade(dev = true)
        f.recordStars("sarah", 1, 3)
        assertNull(f.chestOpening.value)
    }

    @Test fun ac_tre_31_the_collection_survives_a_restart() = runTest {
        val store = InMemoryKeyValueStore()
        val f = facade(store = store)
        f.recordStars("sarah", 1, 3)
        val id = checkNotNull(f.chestOpening.value).item.id
        assertTrue(id in facade(store = store).chests.owned.value)
    }
}
