package app.chesstier.journey

import app.chesstier.data.PlayerProfile
import app.chesstier.home.HomeUiState
import kotlin.test.Test
import kotlin.test.assertEquals

class EloProgressionTest {
    private val openBoss = JourneyProgress(listOf(FloorProgress.ChallengeOpen(5)) + List(11) { FloorProgress.Locked })

    @Test fun newProfileStartsAtZero() = assertEquals(0, PlayerProfile().estimatedRating)

    @Test fun beatingTheBossLandsExactlyOnTheNextBand() {
        val outcome = checkNotNull(openBoss.finishChallenge(1, 1.0, rating = 380, date = "d"))
        assertEquals(400, outcome.rating)
        assertEquals(400, EloRules.bandFloor(outcome.journey))
    }

    @Test fun losingTheBossNeverDropsBelowTheBandOrRaises() {
        val outcome = checkNotNull(openBoss.finishChallenge(1, 0.0, rating = 380, date = "d"))
        assertEquals(true, outcome.rating in 0..380)
    }

    @Test fun homeShowsTheMeterOfTheCurrentBand() {
        val state = HomeUiState.from(PlayerProfile(estimatedRating = 120), JourneyProgress(), null)
        assertEquals(EloMeter(120, 0, 400), state.meter)
        assertEquals(120, state.elo)
    }

    @Test fun oldSavedEloAboveTheCeilingIsShownCapped() {
        val state = HomeUiState.from(PlayerProfile(estimatedRating = 1200), JourneyProgress(), null)
        assertEquals(400, state.elo)
    }
}
