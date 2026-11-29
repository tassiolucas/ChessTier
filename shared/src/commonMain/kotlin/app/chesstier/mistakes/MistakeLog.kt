package app.chesstier.mistakes

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlinx.serialization.Serializable

private const val MAX_THEME_LENGTH = 40
private const val MAX_SOURCE_LENGTH = 60

/** Where in the app the player got a position wrong (#569). The key is what is saved, so never rename one. */
@Serializable
enum class MistakeOrigin(val key: String) {
    LESSON("lesson"), PUZZLE("puzzle"), OPENING("opening"), TACTICS("tactics"), GAME("game"),
    /** A free game against the engine, commented by the player's tutor (#597); the source is "engine|tutor", see [MistakeOriginLabel]. */
    FREE_GAME("free_game"),
}

/**
 * A validated mistake about to enter the [MistakeLog]: [fen] has the player to move, [bestUci] is the legal move that was right.
 * [source] names the lesson, opening or opponent; [theme] is what the position teaches (both are text for the screen).
 */
class MistakeCandidate private constructor(
    val fen: String, val bestUci: String, val origin: MistakeOrigin, val source: String, val theme: String,
) {
    /** One entry per position and right move, wherever the player met it: the same slip from two places is one repeated mistake. */
    val id: String get() = idOf(fen, bestUci)

    companion object {
        /** Null unless [fen] parses, [bestUci] is legal there and [theme] says something: this is the boundary, inside we trust it. */
        fun of(origin: MistakeOrigin, fen: String, bestUci: String, source: String, theme: String): MistakeCandidate? {
            val move = Move.fromUci(bestUci) ?: return null
            val legal = runCatching { ChessGame.fromFen(fen).isLegal(move) }.getOrDefault(false)
            if (!legal || theme.isBlank()) return null
            return MistakeCandidate(fen.trim(), bestUci, origin, source.trim().take(MAX_SOURCE_LENGTH), theme.trim().take(MAX_THEME_LENGTH))
        }

        /**
         * The player's own mistake or blunder in a game: the position before the move and the engine's best move.
         * Null for any other quality, when the engine had no better move, or when the move played was already the best.
         * [freeTutor] is the tutor who commented a free game against the engine [opponent] (#597); null for a tutor's own challenge.
         */
        fun fromGame(result: app.chesstier.analysis.MoveAnalysis, opponent: String, freeTutor: String? = null): MistakeCandidate? {
            val blunder = result.quality == app.chesstier.analysis.MoveQuality.BLUNDER
            if (!blunder && result.quality != app.chesstier.analysis.MoveQuality.MISTAKE) return null
            val best = result.bestUci?.takeIf { it != result.uci } ?: return null
            val (origin, source) = if (freeTutor.isNullOrBlank()) MistakeOrigin.GAME to opponent
            else MistakeOrigin.FREE_GAME to MistakeOriginLabel.freeSource(opponent, freeTutor)
            // The theme is the tactic the player missed (Garfo, Mate em 1...); "Erro na partida" only when the position says nothing tactical.
            val theme = TacticalThemes.ofMissedMove(result.fenBefore, best, result.before.best) ?: if (blunder) "Erro grave na partida" else "Erro na partida"
            return of(origin, result.fenBefore, best, source, theme)
        }

        fun idOf(fen: String, bestUci: String): String = fen.trim().split(Regex("\\s+")).take(4).joinToString(" ") + "|" + bestUci
    }
}

/**
 * One position the player got wrong. [correctDays] are the distinct UTC epoch days on which it was then played right
 * since the last miss; once there are [required] of them the entry is [mastered] and leaves the queue.
 */
@Serializable
data class MistakeEntry(
    val id: String,
    val fen: String,
    val bestUci: String,
    val origin: MistakeOrigin,
    val source: String,
    val theme: String,
    val misses: Int,
    val lastMissedDay: Long,
    val correctDays: List<Long> = emptyList(),
    val dueDay: Long,
) {
    /** A first slip needs two right answers on different days; a position missed again needs three. */
    val required: Int get() = if (misses >= 2) REPEAT_CORRECT_DAYS else FIRST_CORRECT_DAYS
    val mastered: Boolean get() = correctDays.size >= required

    /** Newest first, with a bonus for each repeat of the mistake. */
    internal val priority: Long get() = lastMissedDay + (misses - 1) * REPEAT_BONUS_DAYS

    companion object {
        const val FIRST_CORRECT_DAYS = 2
        const val REPEAT_CORRECT_DAYS = 3
        const val REPEAT_BONUS_DAYS = 3L

        /** Wait after the 1st, 2nd... right answer, in days. */
        val INTERVAL_DAYS = listOf(1L, 3L, 7L)
    }
}

/**
 * Immutable log of the player's mistakes with its spaced-repetition queue (#569). Days are UTC epoch days.
 * A mistake is due the day it happens; each right answer on a later, different day pushes it out (1, then 3 days);
 * a new miss starts it over. Mastered entries stay (to remember it was a repeat) until the log is full.
 */
@Serializable
class MistakeLog(val entries: List<MistakeEntry> = emptyList()) {
    val size: Int get() = entries.size

    /** Entries still to be learned. */
    val pending: List<MistakeEntry> get() = entries.filterNot { it.mastered }

    /** Entries to review on [day]: not mastered and due, best first (most recent and most repeated), then by id. */
    fun due(day: Long): List<MistakeEntry> =
        pending.filter { it.dueDay <= day }.sortedWith(compareByDescending<MistakeEntry> { it.priority }.thenBy { it.id })

    fun find(id: String): MistakeEntry? = entries.firstOrNull { it.id == id }

    /** The player got [mistake] wrong on [day]: new entry, or one more miss that wipes the right answers so far. */
    fun recordMiss(mistake: MistakeCandidate, day: Long): MistakeLog {
        val previous = find(mistake.id)
        val entry = MistakeEntry(
            id = mistake.id, fen = mistake.fen, bestUci = mistake.bestUci, origin = mistake.origin,
            source = mistake.source, theme = mistake.theme,
            misses = (previous?.misses ?: 0) + 1, lastMissedDay = day, dueDay = day,
        )
        return MistakeLog(trimmed(entries.filterNot { it.id == mistake.id } + entry))
    }

    /**
     * The player played [id] right on [day]. It counts only on a day after the last miss and different from the other right
     * answers; any right answer that day takes it out of today's queue. Unknown id: no change.
     */
    fun recordCorrect(id: String, day: Long): MistakeLog {
        val entry = find(id) ?: return this
        val counts = day > entry.lastMissedDay && day !in entry.correctDays
        val next = if (counts) {
            val days = entry.correctDays + day
            entry.copy(correctDays = days, dueDay = day + MistakeEntry.INTERVAL_DAYS[(days.size - 1).coerceAtMost(MistakeEntry.INTERVAL_DAYS.lastIndex)])
        } else entry.copy(dueDay = maxOf(entry.dueDay, day + 1))
        return MistakeLog(entries.map { if (it.id == id) next else it })
    }

    /** Keeps the log bounded: over [MAX_ENTRIES] the mastered ones go first (oldest miss first), then the oldest pending. */
    private fun trimmed(all: List<MistakeEntry>): List<MistakeEntry> {
        if (all.size <= MAX_ENTRIES) return all
        val drop = all.sortedWith(compareBy<MistakeEntry>({ !it.mastered }, { it.lastMissedDay })).take(all.size - MAX_ENTRIES).map { it.id }.toSet()
        return all.filterNot { it.id in drop }
    }

    companion object {
        const val MAX_ENTRIES = 300
    }
}
