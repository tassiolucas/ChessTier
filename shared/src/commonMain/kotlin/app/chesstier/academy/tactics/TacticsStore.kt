package app.chesstier.academy.tactics

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.Serializable

@Serializable
data class TacticsState(
    val rating: Glicko2Rating = Glicko2Rating(),
    val solved: Set<String> = emptySet(),
    val woodpecker: WoodpeckerProgress = WoodpeckerProgress(),
)

class TacticsStore(private val store: KeyValueStore) {
    fun load(): TacticsState = TacticsState()
    fun save(state: TacticsState) {}
}
