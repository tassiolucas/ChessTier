package app.chesstier.trail

import kotlinx.serialization.Serializable

enum class StopState { DONE, CURRENT, LOCKED }

/**
 * Player progress on a [Trail]. Stops are strictly sequential, so [completed] is the whole state;
 * [positionsSolved] counts solved positions of the current puzzle stop. Never touches the rating.
 */
@Serializable
data class TrailProgress(val completed: Int = 0, val positionsSolved: Int = 0) {
    fun stateOf(trail: Trail, number: Int): StopState = StopState.LOCKED
    fun currentStop(trail: Trail): TrailStop? = null
    fun bossUnlocked(trail: Trail): Boolean = false
    fun solvePosition(trail: Trail): TrailProgress? = null
    fun completeStop(trail: Trail): TrailProgress? = null
}
