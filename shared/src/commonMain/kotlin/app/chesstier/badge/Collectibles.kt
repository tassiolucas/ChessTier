package app.chesstier.badge

import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster

/** What a slot of the Colecionáveis grid shows: won, the floor being played, or not reached yet. */
enum class CollectibleState { Earned, InPlay, Locked }

/** One slot of the Colecionáveis tab: the floor insignia and its state. */
data class Collectible(val opponentId: String, val insigniaId: String, val floor: Int, val state: CollectibleState) {
    val earned: Boolean get() = state == CollectibleState.Earned
}

/** Every insignia of the journey in floor order, flagged by what the player has won. */
fun collectibles(journey: JourneyProgress): List<Collectible> {
    val won = journey.insignias.map { it.id }.toSet()
    return Roster.all.map { Collectible(it.id, it.insignia.id, it.floor, if (it.insignia.id in won) CollectibleState.Earned else CollectibleState.Locked) }
}
