package app.chesstier.dev

import app.chesstier.badge.Collectible
import app.chesstier.badge.CollectibleState
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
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

/**
 * Release state of the trail as the app shows it. With [devMode] every stop and the boss are open; without it, the
 * real progress as is. A view only: the real progress is never changed or saved by it.
 */
fun LessonProgress.released(devMode: Boolean): LessonProgress = if (devMode) LessonProgress(completed = TutorLessons.STOPS) else this

/** Release state of the journey as the app shows it: with [devMode] every floor and opponent is open. A view only. */
fun JourneyProgress.released(devMode: Boolean): JourneyProgress = if (devMode) allUnlocked() else this

/** Colecionáveis as the tab shows them: with [devMode] every insignia counts as earned. A view only; nothing is saved. */
fun List<Collectible>.released(devMode: Boolean): List<Collectible> =
    if (devMode) map { it.copy(state = CollectibleState.Earned) } else this

/** Every floor before the last counts as won, the last one is open: all opponents can be played. */
private fun JourneyProgress.allUnlocked(): JourneyProgress = copy(
    floors = floors.mapIndexed { i, f ->
        when {
            i < floors.lastIndex -> FloorProgress.Won
            f == FloorProgress.Locked -> FloorProgress.Unlocked
            else -> f
        }
    },
)
