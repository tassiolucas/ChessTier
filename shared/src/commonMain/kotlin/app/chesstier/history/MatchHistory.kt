package app.chesstier.history

import app.chesstier.data.GameRecord
import app.chesstier.data.playerScore
import app.chesstier.engagement.LocalDay
import app.chesstier.engagement.UtcOffset
import app.chesstier.journey.Opponent
import app.chesstier.journey.Roster
import app.chesstier.match.PgnMoves
import app.chesstier.platform.CivilDate
import app.chesstier.platform.civilDate
import app.chesstier.platform.epochMillisOfIso

enum class MatchOutcome { WIN, DRAW, LOSS }

/** How a saved game was played. Saves from before the history only tell a free game from a journey one. */
enum class MatchKind(val key: String) {
    FREE("free"), LESSON("lesson"), CHALLENGE("challenge"), PROOF("proof"), JOURNEY("journey");

    companion object {
        /** Boundary: an unknown or missing [GameRecord.mode] falls back to what older saves can tell. */
        fun of(record: GameRecord): MatchKind =
            entries.firstOrNull { it.key == record.mode } ?: if (record.free) FREE else JOURNEY

        /** The kind of the game that just ended, from the marks the match carried; they are checked in this order. */
        fun of(free: Boolean, challenge: Boolean, lesson: Boolean, proof: Boolean): MatchKind = when {
            free -> FREE
            challenge -> CHALLENGE
            lesson -> LESSON
            proof -> PROOF
            else -> JOURNEY
        }
    }
}

/** When a game was played, as the list groups it: relative for the last two days, a calendar date before that. */
sealed interface MatchDay {
    data object Today : MatchDay
    data object Yesterday : MatchDay
    /** [sameYear] false asks the screen to show the year too. */
    data class OnDate(val date: CivilDate, val sameYear: Boolean) : MatchDay
    /** The save has no readable date (hand-written seed, another version). */
    data object Unknown : MatchDay
}

/** One finished game as a row of the history (AC-PAR-06). [record] is what the review and the replay open. */
data class MatchEntry(
    val record: GameRecord,
    val outcome: MatchOutcome,
    val kind: MatchKind,
    /** The tutor across the board; null against the plain engine. */
    val opponent: Opponent?,
    val engineElo: Int,
    val playedWhite: Boolean,
    /** Moves played by both sides, one per half-move: the same count the move bar of the replay shows (AC-PAR-15). */
    val moves: Int,
    /** "xeque-mate", "tempo esgotado"...; null when the save has none. */
    val endReason: String?,
    val lessonNumber: Int?,
    val playedAtMs: Long?,
) {
    val id: String get() = record.id
}

enum class MatchFilter {
    ALL, WINS, DRAWS, LOSSES;

    fun accepts(outcome: MatchOutcome): Boolean = when (this) {
        ALL -> true
        WINS -> outcome == MatchOutcome.WIN
        DRAWS -> outcome == MatchOutcome.DRAW
        LOSSES -> outcome == MatchOutcome.LOSS
    }
}

/**
 * Numbers of the header, over every game (the filter does not change them). [winStreak] counts wins in a row from the
 * newest game back; [bestWinStreak] is the longest run ever, so a broken streak still shows what to beat.
 */
data class MatchStats(val total: Int, val wins: Int, val draws: Int, val losses: Int, val winStreak: Int, val bestWinStreak: Int) {
    /** Chess score in percent: a win is a point, a draw half. Zero with no games. */
    val scorePercent: Int get() = if (total == 0) 0 else ((wins * 2 + draws) * 100 + total) / (total * 2)

    /** The current run equals the record (and is a real run): the header celebrates it. */
    val onRecordStreak: Boolean get() = winStreak >= 2 && winStreak == bestWinStreak

    fun count(filter: MatchFilter): Int = when (filter) {
        MatchFilter.ALL -> total
        MatchFilter.WINS -> wins
        MatchFilter.DRAWS -> draws
        MatchFilter.LOSSES -> losses
    }
}

data class MatchDayGroup(val day: MatchDay, val entries: List<MatchEntry>)

/** Everything the history screen shows, built without Compose. [groups] are newest first, already filtered. */
data class MatchHistoryState(val filter: MatchFilter, val stats: MatchStats, val groups: List<MatchDayGroup>) {
    /** No game was ever finished: the screen invites to play instead of showing an empty list. */
    val neverPlayed: Boolean get() = stats.total == 0

    /** There are games, but none passes the filter. */
    val filteredOut: Boolean get() = !neverPlayed && groups.isEmpty()

    val shown: Int get() = groups.sumOf { it.entries.size }
}

object MatchHistory {
    /**
     * [records] newest first, as the repository keeps them. Games without a result ("*", empty) never ended and are left out.
     * [today] and [offset] say what "Hoje" is on this device.
     */
    fun of(records: List<GameRecord>, filter: MatchFilter, today: Long, offset: UtcOffset): MatchHistoryState {
        val entries = records.mapNotNull(::entryOf)
        val groups = entries.filter { filter.accepts(it.outcome) }
            .groupBy { dayOf(it.playedAtMs, today, offset) }
            .map { (day, list) -> MatchDayGroup(day, list) }
        return MatchHistoryState(filter, statsOf(entries), groups)
    }

    fun entryOf(record: GameRecord): MatchEntry? {
        val outcome = when (playerScore(record.result, record.userColor)) {
            1.0 -> MatchOutcome.WIN
            0.5 -> MatchOutcome.DRAW
            0.0 -> MatchOutcome.LOSS
            else -> return null
        }
        return MatchEntry(
            record = record, outcome = outcome, kind = MatchKind.of(record),
            opponent = record.opponentId?.let(Roster::byId), engineElo = record.engineElo,
            playedWhite = record.userColor != "black", moves = PgnMoves.sans(record.pgn).size,
            endReason = record.endReason?.trim()?.takeIf { it.isNotEmpty() },
            lessonNumber = record.lessonNumber?.takeIf { it > 0 },
            playedAtMs = playedAtMs(record),
        )
    }

    /** [entries] newest first. */
    fun statsOf(entries: List<MatchEntry>): MatchStats {
        var best = 0
        var run = 0
        entries.asReversed().forEach { e -> // oldest to newest
            run = if (e.outcome == MatchOutcome.WIN) run + 1 else 0
            best = maxOf(best, run)
        }
        return MatchStats(
            total = entries.size,
            wins = entries.count { it.outcome == MatchOutcome.WIN },
            draws = entries.count { it.outcome == MatchOutcome.DRAW },
            losses = entries.count { it.outcome == MatchOutcome.LOSS },
            winStreak = entries.takeWhile { it.outcome == MatchOutcome.WIN }.size,
            bestWinStreak = best,
        )
    }

    /**
     * Whose face and board the review of [record] wears: the tutor of that game. Null for a free game (its review has no tutor,
     * AC-JOG-12) and for a game without a roster opponent; the match screen then follows the current floor, as before.
     */
    fun reviewTutorId(record: GameRecord): String? =
        if (record.free) null else record.opponentId?.let(Roster::byId)?.id

    /** The saved ISO date; games of the app also carry the clock in the id (`<millis>-<random>`), used when the date is unreadable. */
    private fun playedAtMs(record: GameRecord): Long? =
        epochMillisOfIso(record.playedAt) ?: record.id.substringBefore('-').toLongOrNull()?.takeIf { it > MIN_PLAUSIBLE_MS }

    private fun dayOf(playedAtMs: Long?, today: Long, offset: UtcOffset): MatchDay {
        val day = playedAtMs?.let { LocalDay.of(it, offset) } ?: return MatchDay.Unknown
        return when (today - day) {
            0L -> MatchDay.Today
            1L -> MatchDay.Yesterday
            else -> MatchDay.OnDate(civilDate(day), sameYear = civilDate(day).year == civilDate(today).year)
        }
    }

    /** 2020-01-01: an id that does not start with a clock reading of the app's lifetime is not a date. */
    private const val MIN_PLAUSIBLE_MS = 1_577_836_800_000L
}
