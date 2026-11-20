package app.chesstier.academy.openings

/**
 * Playback of a ficha's line from the initial position, move by move. Immutable: the UI holds one value and
 * replaces it; the line length is passed per call because a variant can be shorter or longer than the main line.
 * With [reduceMotion] nothing ever plays by itself: the user steps through the line.
 */
data class FichaReplay(val ply: Int, val playing: Boolean, val reduceMotion: Boolean) {
    /** Next move of the automatic playback; stops (stays on the final position) after the last one. */
    fun tick(total: Int): FichaReplay {
        if (!playing) return this
        val next = (ply + 1).coerceAtMost(total)
        return copy(ply = next, playing = next < total)
    }

    /** Buttons to show under the board for the current state; at the end a single "again" (no two buttons doing the same). */
    fun controls(total: Int): List<ReplayControl> = when {
        ply >= total -> listOf(ReplayControl.AGAIN)
        reduceMotion -> listOf(ReplayControl.RESTART)
        playing -> listOf(ReplayControl.PAUSE, ReplayControl.RESTART)
        else -> listOf(ReplayControl.RESUME, ReplayControl.RESTART)
    }

    fun pause() = copy(playing = false)

    /** Any tap on the board or the move bar. */
    fun touch() = pause()

    /** Continues; from the final position it plays again from the start. */
    fun resume(total: Int): FichaReplay = when {
        reduceMotion -> this
        ply >= total -> copy(ply = 0, playing = true)
        else -> copy(playing = true)
    }

    fun restart() = copy(ply = 0, playing = !reduceMotion)

    fun seek(to: Int, total: Int) = copy(ply = to.coerceIn(0, total), playing = false)
    fun next(total: Int) = seek(ply + 1, total)
    fun prev() = seek(ply - 1, Int.MAX_VALUE)

    companion object {
        /** About a move per second and a bit: slow enough to follow and read the move bar. */
        const val STEP_MS = 1200L

        fun start(reduceMotion: Boolean) = FichaReplay(ply = 0, playing = !reduceMotion, reduceMotion = reduceMotion)
    }
}

/** What a replay button does: pause, continue from here, start over mid-line, or start over after the line ended. */
enum class ReplayControl { PAUSE, RESUME, RESTART, AGAIN }
