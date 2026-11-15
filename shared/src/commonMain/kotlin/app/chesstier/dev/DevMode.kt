package app.chesstier.dev

import app.chesstier.journey.JourneyProgress
import app.chesstier.trail.Trail
import app.chesstier.trail.TrailProgress

/** Turns raw accelerometer samples into "the phone was shaken". Pure: the platform only feeds samples. */
class ShakeDetector(
    private val thresholdG: Float = 2.7f,
    private val shakesNeeded: Int = 3,
    private val windowMs: Long = 1_000,
    private val minGapMs: Long = 100,
    private val cooldownMs: Long = 2_000,
) {
    /** [x], [y], [z] in m/s², gravity included. True on the sample that completes a shake gesture. */
    fun onSample(timeMs: Long, x: Float, y: Float, z: Float): Boolean = false
}

/** Dev-only progress shortcuts; the app wires them only in debug builds. */
fun TrailProgress.completedUpTo(trail: Trail, stops: Int): TrailProgress = this

fun JourneyProgress.allUnlocked(): JourneyProgress = this
