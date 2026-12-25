package app.chesstier.chest

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.Roster
import app.chesstier.xp.XpSource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** AC-TRE-31 (#977): the chest draws visual items by rarity; the draw is deterministic with an injected Random. */
class ChestTest {
    /** A Random that answers the scripted values, so the table of odds can be checked at its edges. */
    private class Scripted(vararg val values: Int) : Random() {
        private var i = 0
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextInt(until: Int): Int = values[i++ % values.size].coerceAtMost(until - 1)
    }

    @Test fun ac_tre_31_the_table_of_odds_is_70_25_5() {
        assertEquals(70, ChestRarity.COMMON.percent); assertEquals(25, ChestRarity.RARE.percent); assertEquals(5, ChestRarity.EPIC.percent)
        assertEquals(100, ChestRarity.entries.sumOf { it.percent })
        assertEquals(ChestRarity.COMMON, ChestDraw.rarityOf(0)); assertEquals(ChestRarity.COMMON, ChestDraw.rarityOf(69))
        assertEquals(ChestRarity.RARE, ChestDraw.rarityOf(70)); assertEquals(ChestRarity.RARE, ChestDraw.rarityOf(94))
        assertEquals(ChestRarity.EPIC, ChestDraw.rarityOf(95)); assertEquals(ChestRarity.EPIC, ChestDraw.rarityOf(99))
    }

    @Test fun ac_tre_31_same_seed_same_item() {
        val a = ChestDraw.draw(Random(7), emptySet()); val b = ChestDraw.draw(Random(7), emptySet())
        assertEquals(a, b)
    }

    @Test fun ac_tre_31_over_many_draws_the_rarities_follow_the_table() {
        val random = Random(2026)
        val counts = ChestRarity.entries.associateWith { 0 }.toMutableMap()
        repeat(20_000) { val r = ChestDraw.draw(random, emptySet()).item.rarity; counts[r] = counts.getValue(r) + 1 }
        assertTrue(counts.getValue(ChestRarity.COMMON) in 13_500..14_500, counts.toString())
        assertTrue(counts.getValue(ChestRarity.RARE) in 4_700..5_300, counts.toString())
        assertTrue(counts.getValue(ChestRarity.EPIC) in 800..1_200, counts.toString())
    }

    @Test fun ac_tre_31_every_rarity_has_items_and_every_kind_is_in_the_chest() {
        for (r in ChestRarity.entries) assertTrue(ChestCatalog.items.any { it.rarity == r }, "no $r item")
        assertEquals(ChestKind.entries.toSet(), ChestCatalog.items.map { it.kind }.toSet())
        assertEquals(ChestCatalog.items.size, ChestCatalog.items.map { it.id }.toSet().size, "duplicated item id")
    }

    @Test fun ac_tre_31_items_only_point_at_things_that_exist() {
        for (i in ChestCatalog.items) when (i.kind) {
            ChestKind.BOARD -> assertTrue(CommonBoardSet.entries.any { it.id == i.ref } && i.ref != CommonBoardSet.DEFAULT.id, i.id)
            ChestKind.PIECES, ChestKind.PORTRAIT -> assertTrue(Roster.byId(i.ref) != null, i.id)
            ChestKind.LINE -> assertTrue(Roster.byId(i.ref) != null && i.text.orEmpty().length in 20..160, i.id)
        }
    }

    @Test fun ac_tre_31_a_repeated_item_becomes_xp_by_rarity() {
        val item = ChestCatalog.items.first { it.rarity == ChestRarity.RARE }
        val got = ChestDraw.resolve(item, owned = setOf(item.id))
        assertTrue(got.duplicate); assertEquals(25, got.xp)
        val common = ChestCatalog.items.first { it.rarity == ChestRarity.COMMON }
        assertEquals(10, ChestDraw.resolve(common, setOf(common.id)).xp)
        assertEquals(listOf(10, 25, 50), ChestRarity.entries.map { it.duplicateXp })
        assertFalse(ChestDraw.resolve(item, owned = emptySet()).duplicate)
        assertEquals(0, ChestDraw.resolve(item, owned = emptySet()).xp)
    }

    @Test fun ac_tre_31_xp_sources_match_the_duplicate_values() {
        assertEquals(ChestRarity.entries.map { it.duplicateXp }, ChestRarity.entries.map { XpSource.ofChestDuplicate(it).amount })
    }

    @Test fun ac_tre_31_a_new_item_is_owned_and_marked_new_until_seen_and_survives_a_restart() {
        val kv = InMemoryKeyValueStore()
        val store = ChestStore(kv)
        val opening = store.open(ChestTrigger.WORKOUT, Random(1))
        assertFalse(opening.duplicate)
        assertTrue(opening.item.id in store.owned.value && opening.item.id in store.fresh.value)
        val again = ChestStore(kv) // restart
        assertTrue(opening.item.id in again.owned.value && opening.item.id in again.fresh.value)
        again.markSeen(opening.item.id)
        assertFalse(opening.item.id in ChestStore(kv).fresh.value)
        assertTrue(opening.item.id in ChestStore(kv).owned.value)
    }

    @Test fun ac_tre_31_opening_an_owned_item_again_gives_xp_and_no_new_mark() {
        val store = ChestStore(InMemoryKeyValueStore())
        val first = store.open(ChestTrigger.EXAM, Random(5)); store.markSeen(first.item.id)
        val second = store.open(ChestTrigger.EXAM, Random(5))
        assertEquals(first.item, second.item); assertTrue(second.duplicate); assertEquals(first.item.rarity.duplicateXp, second.xp)
        assertFalse(first.item.id in store.fresh.value)
    }

    @Test fun ac_tre_31_unreadable_saved_data_starts_empty() {
        val kv = InMemoryKeyValueStore().also { it.putString("chest_book", "{not json") }
        assertTrue(ChestStore(kv).owned.value.isEmpty())
        kv.putString("chest_book", """{"owned":["nao-existe","${ChestCatalog.items.first().id}"],"fresh":["nao-existe"]}""")
        assertEquals(setOf(ChestCatalog.items.first().id), ChestStore(kv).owned.value)
        assertTrue(ChestStore(kv).fresh.value.isEmpty())
    }

    @Test fun ac_tre_31_scripted_rolls_pick_the_edges() {
        assertEquals(ChestRarity.EPIC, ChestDraw.draw(Scripted(95, 0), emptySet()).item.rarity)
        assertNotEquals(ChestRarity.EPIC, ChestDraw.draw(Scripted(94, 0), emptySet()).item.rarity)
    }
}
