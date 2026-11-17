package app.chesstier.game

import app.chesstier.data.KeyValueStore

/** How fast pieces glide across the board (#357). Read by the board and by the opponent slide (#358). */
enum class AnimationSpeed(val id: String, val slideMs: Int) {
    SLOW("slow", 0),
    NORMAL("normal", 0),
    FAST("fast", 0),
}

/** Persisted choice of [AnimationSpeed] (game settings menu). */
class AnimationSpeedPreference(private val store: KeyValueStore) {
    var selected: AnimationSpeed = AnimationSpeed.NORMAL
        private set

    fun select(speed: AnimationSpeed) {
        selected = speed
    }
}
