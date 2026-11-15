package app.chesstier.trail

import kotlinx.serialization.Serializable

enum class StopState { DONE, CURRENT, LOCKED }

/**
 * Player progress on a [Trail]. Stops are strictly sequential, so [completed] is the whole state;
 * [positionsSolved] counts solved positions of the current puzzle stop. Never touches the rating.
 */
@Serializable
data class TrailProgress(val completed: Int = 0, val positionsSolved: Int = 0) {
    init {
        require(completed in 0..Trail.STOPS) { "invalid completed stops: $completed" }
        require(positionsSolved >= 0) { "invalid solved positions: $positionsSolved" }
        require(completed < Trail.STOPS || positionsSolved == 0) { "finished trail has no stop in progress" }
    }

    fun stateOf(trail: Trail, number: Int): StopState = when {
        number <= completed -> StopState.DONE
        number == completed + 1 && number <= trail.stops.size -> StopState.CURRENT
        else -> StopState.LOCKED
    }

    /** The stop to play now; null once all are done. */
    fun currentStop(trail: Trail): TrailStop? = trail.stops.getOrNull(completed)

    /** The boss opens only after every stop is done. */
    fun bossUnlocked(trail: Trail): Boolean = completed == trail.stops.size

    /** One more position solved on the current puzzle stop; completes the stop at the last one. Null if the current stop is not a puzzle stop. */
    fun solvePosition(trail: Trail): TrailProgress? {
        val kind = currentStop(trail)?.kind as? StopKind.Puzzles ?: return null
        val solved = positionsSolved + 1
        return if (solved >= kind.positions) TrailProgress(completed + 1) else copy(positionsSolved = solved)
    }

    /** Finishes the current game stop. Null if there is none (puzzle stops finish through [solvePosition]). */
    fun completeStop(trail: Trail): TrailProgress? {
        val stop = currentStop(trail) ?: return null
        return if (stop.kind is StopKind.Puzzles) null else TrailProgress(completed + 1)
    }
}
