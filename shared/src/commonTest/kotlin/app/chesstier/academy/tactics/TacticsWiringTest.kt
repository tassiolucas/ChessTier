package app.chesstier.academy.tactics

import app.chesstier.navigation.Destination
import app.chesstier.puzzle.LessonPosition
import kotlin.test.Test
import kotlin.test.assertEquals

class TacticsWiringTest {
    @Test fun destinationsRoundTripTheirKeys() {
        listOf(Destination.AcademyTactics, Destination.AcademyTacticsPlay("theme:fork"), Destination.AcademyTacticsPlay("daily"))
            .forEach { assertEquals(it, Destination.fromKey(it.key)) }
        assertEquals(null, Destination.fromKey("academy-tactics:"))
    }

    @Test fun woodpeckerSetIsTwelveSpreadPositionsAndStable() {
        val pool = (1..100).map { LessonPosition("p%03d".format(it), "f", listOf("a1a2"), 800 + it * 10, emptySet()) }
        val set = WoodpeckerSet.of(pool)
        assertEquals(12, set.size)
        assertEquals(set, WoodpeckerSet.of(pool.shuffled(kotlin.random.Random(3))))
        assertEquals(listOf("p001", "p009"), set.take(2).map { it.id })
        assertEquals(5, WoodpeckerSet.of(pool.take(5)).size)
    }
}
