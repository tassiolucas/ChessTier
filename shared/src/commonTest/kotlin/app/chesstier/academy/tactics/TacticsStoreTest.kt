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
