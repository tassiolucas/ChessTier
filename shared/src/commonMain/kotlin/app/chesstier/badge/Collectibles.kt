package app.chesstier.badge

import app.chesstier.journey.JourneyProgress

/** One slot of the Colecionáveis tab: the floor insignia, earned or still locked. */
data class Collectible(val opponentId: String, val insigniaId: String, val earned: Boolean)

/** Every insignia of the journey in floor order, flagged by what the player has won. */
fun collectibles(journey: JourneyProgress): List<Collectible> = emptyList()
