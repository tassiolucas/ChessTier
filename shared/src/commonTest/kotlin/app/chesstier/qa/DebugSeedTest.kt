package app.chesstier.qa

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.EngineKind
import app.chesstier.game.AnimationSpeed
import app.chesstier.game.AnimationSpeedPreference
import app.chesstier.game.FreeMatchColor
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DebugSeedTest {
    @Test
    fun `parses every key`() {
        val seed = DebugSeed.parse(mapOf(
            "name" to "Ana", "coach" to "sarah", "elo" to "900", "games" to "7",
            "firstSteps" to "1", "completed" to "10", "anim" to "fast", "lastGame" to "true",
        ))
        assertEquals(DebugSeed("Ana", "sarah", 900, 7, true, 10, AnimationSpeed.FAST, true), seed)
    }

    @Test
    fun `no parameter is an empty seed`() {
        assertTrue(DebugSeed.parse(emptyMap())!!.isEmpty)
    }

    @Test
    fun `an invalid value rejects the whole seed`() {
        listOf(
            mapOf("elo" to "abc"), mapOf("elo" to "9999"), mapOf("completed" to "16"), mapOf("completed" to "-1"),
            mapOf("firstSteps" to "maybe"), mapOf("anim" to "warp"), mapOf("coach" to "Sarah Lia"),
        ).forEach { assertNull(DebugSeed.parse(it), it.toString()) }
    }

    @Test
    fun `apply writes what the app reads`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed("Ana", "sarah", 900, 7, completed = 10, animation = AnimationSpeed.SLOW, lastGame = true).apply(store)
        val repo = LocalProgressRepository(store)
        val profile = repo.getProfile()
        assertEquals(listOf("Ana", "sarah", 900, 7), listOf(profile.name, profile.coachId, profile.estimatedRating, profile.gamesPlayed))
        val progress = repo.getLessonProgress("sarah")
        assertEquals(10, progress.completed)
        assertTrue(progress.firstStepsDone)
        assertEquals(AnimationSpeed.SLOW, AnimationSpeedPreference(store).selected)
        assertEquals("debug-seed-game", repo.recentGames(1).single().id)
        assertEquals(7, profile.gamesPlayed) // the sample game does not count for the rating
    }

    @Test
    fun `first steps alone unlocks lesson 1 and leaves the rest`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed(firstSteps = true).apply(store)
        val repo = LocalProgressRepository(store)
        assertTrue(repo.getLessonProgress("sarah").firstSteps)
        assertEquals(0, repo.getLessonProgress("sarah").completed)
        assertFalse(repo.recentGames(1).isNotEmpty())
    }

    @Test
    fun `free match defaults and validation`() {
        val setup = debugFreeMatch(emptyMap())!!
        assertEquals(listOf(EngineKind.HUMAN_MAIA, 1200, FreeMatchColor.WHITE, null), listOf(setup.engine, setup.elo, setup.color, setup.startFen))
        val fen = "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1"
        assertEquals(fen, debugFreeMatch(mapOf("fen" to fen))!!.startFen)
        assertNull(debugFreeMatch(mapOf("fen" to "not a fen")))
        assertNull(debugFreeMatch(mapOf("color" to "green")))
        assertNull(debugFreeMatch(mapOf("elo" to "-5")))
    }
}
