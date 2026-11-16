package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TacticsCatalogTest {
    @Test fun everyGroupHasThemes() {
        TacticsGroup.entries.forEach { assertTrue(TacticsCatalog.inGroup(it).isNotEmpty(), "$it empty") }
    }

    @Test fun levelsAreWithinN1ToN4AndKeysAreUnique() {
        val all = TacticsCatalog.themes
        assertTrue(all.isNotEmpty())
        assertTrue(all.all { it.levels.first in 1..4 && it.levels.last in 1..4 && it.levels.first <= it.levels.last })
        assertEquals(all.size, all.map { it.key }.toSet().size)
    }

    @Test fun lookupFollowsTheLichessKeysAndGroups() {
        assertEquals(TacticsGroup.MOTIVES, assertNotNull(TacticsCatalog.byKey("fork")).group)
        assertEquals(1..2, assertNotNull(TacticsCatalog.byKey("skewer")).levels)
        assertEquals(TacticsGroup.MATES, assertNotNull(TacticsCatalog.byKey("backRankMate")).group)
        assertEquals(TacticsGroup.PHASE, assertNotNull(TacticsCatalog.byKey("endgame")).group)
        assertEquals(null, TacticsCatalog.byKey("nope"))
    }
}
