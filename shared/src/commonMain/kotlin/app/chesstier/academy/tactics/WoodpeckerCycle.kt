package app.chesstier.academy.tactics

import kotlinx.serialization.Serializable

/** One finished pass over a set: [seconds] on the clock, [solved] of [total] positions. */
@Serializable
data class CycleRun(val number: Int, val seconds: Int, val solved: Int, val total: Int) {
    val complete: Boolean get() = total > 0 && solved == total
}

/** Woodpecker method: the same set again and again, each cycle faster. Only a complete, in-order cycle counts. */
@Serializable
data class WoodpeckerProgress(val runs: List<CycleRun> = emptyList()) {
    val nextCycle: Int get() = runs.size + 1

    /** Time to beat in the next cycle (80% of the last one), null before the first is done. */
    val targetSeconds: Int? get() = runs.lastOrNull()?.let { it.seconds * TARGET_PERCENT / 100 }

    fun record(run: CycleRun): WoodpeckerProgress =
        if (run.complete && run.number == nextCycle && run.seconds > 0) copy(runs = runs + run) else this

    private companion object { const val TARGET_PERCENT = 80 }
}
