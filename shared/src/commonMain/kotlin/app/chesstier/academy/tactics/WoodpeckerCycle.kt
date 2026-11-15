package app.chesstier.academy.tactics

import kotlinx.serialization.Serializable

@Serializable
data class CycleRun(val number: Int, val seconds: Int, val solved: Int, val total: Int)

/** Woodpecker method: the same set again and again, each cycle faster. */
@Serializable
data class WoodpeckerProgress(val runs: List<CycleRun> = emptyList()) {
    val nextCycle: Int get() = 1
    /** Time to beat in the next cycle, null before the first one is done. */
    val targetSeconds: Int? get() = null
    fun record(run: CycleRun): WoodpeckerProgress = this
}
