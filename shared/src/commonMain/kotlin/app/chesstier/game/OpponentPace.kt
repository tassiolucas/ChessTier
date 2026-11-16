package app.chesstier.game

import app.chesstier.data.KeyValueStore

/** How long the opponent "thinks" before its move shows on the board (#347). */
enum class OpponentPace(val id: String) {
    FAST("fast"),
    NORMAL("normal"),
    SLOW("slow"),
}

/** Persisted choice of [OpponentPace] (Options screen). */
class OpponentPacePreference(private val store: KeyValueStore) {
    var selected: OpponentPace = OpponentPace.NORMAL
        private set

    fun select(pace: OpponentPace) {
        selected = pace
    }
}

/** Pure rules for the visual pause before the opponent's move. */
object OpponentPause {
    /** Total time the opponent move should take, engine time included. [unit] in 0..1 picks the jitter. */
    fun gameTargetMs(pace: OpponentPace, unit: Double): Long = 0L

    /** Same for the scripted reply after a correct puzzle move. */
    fun puzzleTargetMs(pace: OpponentPace): Long = 0L

    /** The engine's own thinking time counts as part of the pause. */
    fun remainingPauseMs(target: Long, engineMs: Long): Long = target
}
