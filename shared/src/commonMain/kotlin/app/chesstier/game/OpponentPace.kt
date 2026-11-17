package app.chesstier.game

import app.chesstier.data.KeyValueStore

/** How long the opponent "thinks" before its move shows on the board (#347). */
enum class OpponentPace(val id: String, internal val scale: Double) {
    FAST("fast", 0.5),
    NORMAL("normal", 1.0),
    SLOW("slow", 1.7),
}

/** Persisted choice of [OpponentPace] (Options screen). */
class OpponentPacePreference(private val store: KeyValueStore) {
    var selected: OpponentPace =
        OpponentPace.entries.firstOrNull { it.id == store.getString(KEY) } ?: OpponentPace.NORMAL
        private set

    fun select(pace: OpponentPace) {
        selected = pace
        store.putString(KEY, pace.id)
    }

    private companion object {
        const val KEY = "opponent_pace"
    }
}

/** Pure rules for the visual pause before the opponent's move. */
object OpponentPause {
    private const val GAME_MIN_MS = 600.0
    private const val GAME_SPREAD_MS = 400.0
    private const val PUZZLE_MS = 500.0

    /** Total time the opponent move should take, engine time included. [unit] in 0..1 picks the jitter (600-1000 ms at Normal). */
    fun gameTargetMs(pace: OpponentPace, unit: Double): Long =
        ((GAME_MIN_MS + GAME_SPREAD_MS * unit.coerceIn(0.0, 1.0)) * pace.scale).toLong()

    /** Same for the scripted reply after a correct puzzle move. */
    fun puzzleTargetMs(pace: OpponentPace): Long = (PUZZLE_MS * pace.scale).toLong()

    /** The engine's own thinking time counts as part of the pause. */
    fun remainingPauseMs(target: Long, engineMs: Long): Long = (target - engineMs).coerceAtLeast(0L)

    /** Duration of the piece slide itself, so the move reads as motion, not a jump (#358). */
    fun slideMs(pace: OpponentPace): Int = (SLIDE_MS * pace.scale).toInt()
    private const val SLIDE_MS = 260.0
}
