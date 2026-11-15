package app.chesstier.academy.tactics

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TacticsState(
    val rating: Glicko2Rating = Glicko2Rating(),
    val solved: Set<String> = emptySet(),
    val woodpecker: WoodpeckerProgress = WoodpeckerProgress(),
)

/** Boundary for the saved tactics progress: anything unreadable becomes a fresh [TacticsState]. */
class TacticsStore(private val store: KeyValueStore) {
    fun load(): TacticsState =
        store.getString(KEY)?.let { runCatching { json.decodeFromString<TacticsState>(it) }.getOrNull() } ?: TacticsState()

    fun save(state: TacticsState) = store.putString(KEY, json.encodeToString(TacticsState.serializer(), state))

    private companion object {
        const val KEY = "academy_tactics_state"
        val json = Json { ignoreUnknownKeys = true }
    }
}
