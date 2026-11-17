package app.chesstier.game

import app.chesstier.data.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How fast pieces glide across the board (#357). Read by the board and by the opponent slide (#358). */
enum class AnimationSpeed(val id: String, val slideMs: Int) {
    SLOW("slow", 450),
    NORMAL("normal", 260),
    FAST("fast", 130),
}

/** Persisted choice of [AnimationSpeed] (game settings menu). */
class AnimationSpeedPreference(private val store: KeyValueStore) {
    private val state = MutableStateFlow(
        AnimationSpeed.entries.firstOrNull { it.id == store.getString(KEY) } ?: AnimationSpeed.NORMAL,
    )

    /** Observable choice: the board and the opponent slide (#358) follow it live. */
    val speed: StateFlow<AnimationSpeed> = state.asStateFlow()

    val selected: AnimationSpeed get() = state.value

    fun select(speed: AnimationSpeed) {
        state.value = speed
        store.putString(KEY, speed.id)
    }

    private companion object {
        const val KEY = "animation_speed"
    }
}
