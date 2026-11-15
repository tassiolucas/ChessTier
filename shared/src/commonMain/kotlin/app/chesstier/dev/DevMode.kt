package app.chesstier.dev

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.trail.Trail
import app.chesstier.trail.TrailProgress
import kotlin.math.sqrt

/** Turns raw accelerometer samples into "the phone was shaken". Pure: the platform only feeds samples. */
class ShakeDetector(
    private val thresholdG: Float = 2.7f,
    private val shakesNeeded: Int = 3,
    private val windowMs: Long = 1_000,
    private val minGapMs: Long = 100,
    private val cooldownMs: Long = 2_000,
) {
    /** [x], [y], [z] in m/s², gravity included. True on the sample that completes a shake gesture. */
    fun onSample(timeMs: Long, x: Float, y: Float, z: Float): Boolean {
        if (timeMs < quietUntil) return false
        val g = sqrt(x * x + y * y + z * z) / GRAVITY
        if (g < thresholdG) return false
        // One sustained jolt is one shake: samples closer than minGapMs to the last counted one are ignored.
        if (shakes.isNotEmpty() && timeMs - shakes.last() < minGapMs) return false
        shakes.add(timeMs)
        shakes.removeAll { timeMs - it > windowMs }
        if (shakes.size < shakesNeeded) return false
        shakes.clear()
        quietUntil = timeMs + cooldownMs
        return true
    }

    private val shakes = mutableListOf<Long>()
    private var quietUntil = Long.MIN_VALUE

    private companion object {
        const val GRAVITY = 9.81f
    }
}

/** Dev-only progress shortcuts; the app wires them only in debug builds. */
/** Marks stops 1..[stops] done (the boss opens at the last one). Clamped to the trail; never moves backward. */
fun TrailProgress.completedUpTo(trail: Trail, stops: Int): TrailProgress {
    val target = stops.coerceIn(0, trail.stops.size)
    return if (target <= completed) this else TrailProgress(completed = target)
}

/** Every floor before the last counts as won, the last one is open: all opponents can be played. */
fun JourneyProgress.allUnlocked(): JourneyProgress = JourneyProgress(
    floors.mapIndexed { i, f ->
        when {
            i < floors.lastIndex -> FloorProgress.Won
            f == FloorProgress.Locked -> FloorProgress.Unlocked
            else -> f
        }
    },
)
