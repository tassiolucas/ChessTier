package app.chesstier.badge

import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster

/** One slot of the Colecionáveis tab: the floor insignia, earned or still locked. */
data class Collectible(val opponentId: String, val insigniaId: String, val earned: Boolean)

/** Every insignia of the journey in floor order, flagged by what the player has won. */
fun collectibles(journey: JourneyProgress): List<Collectible> {
    val won = journey.insignias.map { it.id }.toSet()
    return Roster.all.map { Collectible(it.id, it.insignia.id, it.insignia.id in won) }
}
