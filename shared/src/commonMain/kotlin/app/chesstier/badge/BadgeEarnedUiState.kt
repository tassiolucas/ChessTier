package app.chesstier.badge

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster

/** The floor opened by the win: the screen's primary button leads there. */
data class NextStop(val opponentId: String, val floor: Int)

/** "Insignia earned" screen state, built without Compose. Display text is resolved by the UI from the ids. */
data class BadgeEarnedUiState(
    val floor: Int,
    val opponentId: String,
    val deliveredBy: String,
    val insigniaNameKey: String,
    val eloDelta: Int,
    val newElo: Int,
    /** Null on the last floor: nothing is left to unlock. */
    val next: NextStop?,
)

/** Result of a finished challenge: new journey and rating, plus the badge screen when the floor was just conquered. */
data class ChallengeResolution(val journey: JourneyProgress, val rating: Int, val badge: BadgeEarnedUiState?)

/**
 * Applies a challenge result. The badge appears only on the first win of an open challenge:
 * draws, losses, rematches of a Won floor and floors without an open challenge produce no badge.
 * Null when the challenge cannot be played at all (see [JourneyProgress.finishChallenge]).
 */
fun resolveChallenge(journey: JourneyProgress, floor: Int, score: Double, rating: Int): ChallengeResolution? {
    val opponent = Roster.forFloor(floor) ?: return null
    val wasOpen = journey.floor(floor) is FloorProgress.ChallengeOpen
    val outcome = journey.finishChallenge(floor, score, rating) ?: return null
    val conquered = wasOpen && outcome.journey.floor(floor) == FloorProgress.Won
    val badge = if (conquered) {
        BadgeEarnedUiState(
            floor = floor,
            opponentId = opponent.id,
            deliveredBy = opponent.name,
            insigniaNameKey = opponent.insignia.nameKey,
            eloDelta = outcome.rating - rating,
            newElo = outcome.rating,
            next = Roster.forFloor(floor + 1)?.let { NextStop(it.id, it.floor) },
        )
    } else null
    return ChallengeResolution(outcome.journey, outcome.rating, badge)
}
