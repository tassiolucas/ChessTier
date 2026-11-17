package app.chesstier.badge

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BadgeEarnedUiStateTest {
    private fun journey(vararg head: FloorProgress) =
        JourneyProgress(head.toList() + List(Roster.FLOORS - head.size) { FloorProgress.Locked })

    private val open = journey(FloorProgress.ChallengeOpen(4))

    @Test
    fun firstWinOfTheChallengeEarnsTheBadge() {
        val resolution = assertNotNull(resolveChallenge(open, floor = 1, score = 1.0, rating = 380))
        val badge = assertNotNull(resolution.badge)
        assertEquals(1, badge.floor)
        assertEquals("sarah", badge.opponentId)
        assertEquals("Sarah", badge.deliveredBy)
        assertEquals("insignia_sarah_name", badge.insigniaNameKey)
        assertEquals("raffi", badge.next?.opponentId)
        assertEquals(resolution.rating, badge.newElo)
        assertEquals(badge.newElo - 380, badge.eloDelta)
        assertTrue(badge.eloDelta > 0)
        assertEquals(FloorProgress.Won, resolution.journey.floor(1))
        assertEquals(FloorProgress.Unlocked, resolution.journey.floor(2))
    }

    @Test
    fun drawOrLossKeepsTheChallengeOpenWithoutBadge() {
        for (score in listOf(0.0, 0.5)) {
            val resolution = assertNotNull(resolveChallenge(open, 1, score, 380))
            assertNull(resolution.badge)
            assertEquals(open, resolution.journey)
        }
    }

    @Test
    fun rematchOfAConqueredFloorShowsNothing() {
        val won = journey(FloorProgress.Won, FloorProgress.Unlocked)
        assertNull(resolveChallenge(won, 1, 1.0, 600))
    }

    @Test
    fun floorWithoutOpenChallengeShowsNothing() {
        assertNull(resolveChallenge(journey(FloorProgress.Training(2)), 1, 1.0, 380))
        assertNull(resolveChallenge(open, 0, 1.0, 380))
        assertNull(resolveChallenge(open, Roster.FLOORS + 1, 1.0, 380))
    }

    @Test
    fun lastFloorHasNoNextDestination() {
        val last = JourneyProgress(List(Roster.FLOORS - 1) { FloorProgress.Won } + FloorProgress.ChallengeOpen(5))
        val badge = assertNotNull(resolveChallenge(last, Roster.FLOORS, 1.0, 2500)?.badge)
        assertEquals("fabiano", badge.opponentId)
        assertNull(badge.next)
    }
}
