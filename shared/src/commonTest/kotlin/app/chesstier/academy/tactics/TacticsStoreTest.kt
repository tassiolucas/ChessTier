package app.chesstier.academy.tactics

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals

class TacticsStoreTest {
    @Test fun roundTripsRatingSolvedAndCycles() {
        val kv = InMemoryKeyValueStore()
        val state = TacticsState(Glicko2Rating(1320.5, 90.0, 0.059), setOf("a", "b"), WoodpeckerProgress(listOf(CycleRun(1, 600, 12, 12))))
        TacticsStore(kv).save(state)
        assertEquals(state, TacticsStore(kv).load())
    }

    @Test fun missingOrCorruptSaveStartsFresh() {
        val kv = InMemoryKeyValueStore()
        assertEquals(TacticsState(), TacticsStore(kv).load())
        kv.putString("academy_tactics_state", "{not json")
        assertEquals(TacticsState(), TacticsStore(kv).load())
    }
}

class TacticsThemeProgressTest {
    @Test fun recordsSolvedPuzzlesByTheme() {
        val state = TacticsState()
            .withSolved("p1", setOf("fork", "middlegame", "notInCatalog"))
            .withSolved("p2", setOf("fork"))
            .withSolved("p3", setOf("pin"))
        assertEquals(setOf("p1", "p2", "p3"), state.solved)
        assertEquals(2, state.solvedIn("fork"))
        assertEquals(1, state.solvedIn("pin"))
        assertEquals(0, state.solvedIn("skewer"))
        val progress = state.themeProgress()
        assertEquals(TacticsCatalog.themes.size, progress.total)
        assertEquals(3, progress.started) // fork, pin, middlegame; unknown keys ignored
    }

    @Test fun savedThemesSurviveReload() {
        val kv = InMemoryKeyValueStore()
        TacticsStore(kv).save(TacticsState().withSolved("p1", setOf("fork")))
        assertEquals(1, TacticsStore(kv).load().solvedIn("fork"))
    }

    @Test fun oldSaveWithoutThemesStillLoads() {
        val kv = InMemoryKeyValueStore()
        kv.putString("academy_tactics_state", """{"solved":["a","b"]}""")
        val state = TacticsStore(kv).load()
        assertEquals(setOf("a", "b"), state.solved)
        assertEquals(0, state.themeProgress().started)
    }
}
