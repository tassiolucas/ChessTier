package app.chesstier.academy

import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TutorBandsTest {
    @Test fun twelveContiguousFloorsFromZeroToThreeThousand() {
        val all = TutorBands.all
        assertEquals((1..12).toList(), all.map { it.floor })
        assertEquals(0, all.first().minElo)
        assertEquals(3000, all.last().maxElo)
        assertTrue(all.zipWithNext().all { (a, b) -> a.maxElo == b.minElo })
    }

    @Test fun bandsMatchTheCurriculumTable() {
        val edges = listOf(0, 400, 800, 1000, 1200, 1400, 1600, 1800, 2000, 2200, 2400, 2800, 3000)
        assertEquals(edges, TutorBands.all.map { it.minElo } + 3000)
    }

    @Test fun recommendedBandFollowsThePlayerElo() {
        val expected = listOf(0 to 1, 399 to 1, 400 to 2, 999 to 3, 1000 to 4, 1450 to 6, 2399 to 10, 2400 to 11, 2799 to 11, 2800 to 12, 3000 to 12, 3400 to 12, -5 to 1)
        for ((elo, floor) in expected) assertEquals(floor, TutorBands.forElo(elo).floor, "elo $elo")
    }

    @Test fun legacyLevelsMapToTheirEloRanges() {
        assertEquals(1..3, TutorBands.floorsOfLevel(1)) // N1 0-1000
        assertEquals(4..6, TutorBands.floorsOfLevel(2)) // N2 1000-1600
        assertEquals(7..8, TutorBands.floorsOfLevel(3)) // N3 1600-2000
        assertEquals(9..12, TutorBands.floorsOfLevel(4)) // N4 2000+
        assertEquals(4..8, TutorBands.floorsOfLevels(2..3))
    }

    @Test fun everyTacticsThemeAndEndgameLessonHasATutorBand() {
        for (t in TacticsCatalog.themes) assertTrue(TutorBands.floorsOfLevels(t.levels).count() > 0, t.key)
        for (l in EndgameCatalog.lessons) assertTrue(TutorBands.floorsOfLevel(l.level.number).count() > 0, l.id)
    }
}

class TutorBandChipsTest {
    private val firstWon = checkNotNull(
        JourneyProgress(listOf(FloorProgress.ChallengeOpen(5)) + List(11) { FloorProgress.Locked }).finishChallenge(1, 1.0, rating = 380, date = "d"),
    ).journey

    @Test fun contentLevelsBecomeEloSpans() {
        assertEquals(EloSpan(0, 1000), TutorBands.eloSpan(1..1))
        assertEquals(EloSpan(1000, 2000), TutorBands.eloSpan(2..3))
        assertEquals(EloSpan(0, 3000), TutorBands.eloSpan(1..4))
        assertEquals(EloSpan(2000, 3000), TutorBands.eloSpan(4..4))
    }

    @Test fun freshJourneyOnlyMeetsSarahAndHasNoInsignia() {
        assertEquals(setOf(1), TutorBands.unlockedFloors(JourneyProgress()))
        assertEquals(emptySet(), TutorBands.wonFloors(JourneyProgress()))
    }

    @Test fun beatingSarahRevealsRaffiAndGivesTheFirstInsignia() {
        assertEquals(setOf(1, 2), TutorBands.unlockedFloors(firstWon))
        assertEquals(setOf(1), TutorBands.wonFloors(firstWon))
    }
}

class TutorBandsSourceTest {
    @kotlin.test.Test fun bandsAreTheRostersBands() {
        assertEquals(app.chesstier.journey.Roster.all.map { Triple(it.floor, it.eloMin, it.eloMax) }, TutorBands.all.map { Triple(it.floor, it.minElo, it.maxElo) })
    }
}
