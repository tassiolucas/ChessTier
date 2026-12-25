package app.chesstier.gate

import androidx.compose.runtime.Composable
import app.chesstier.AppPlayerBoard
import app.chesstier.data.GameRecord
import app.chesstier.engagement.UtcOffset
import app.chesstier.history.MatchFilter
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchReplay
import app.chesstier.platform.epochMillisOfIso
import app.chesstier.platform.isoTimestamp
import app.chesstier.review.ReviewAvailability
import app.chesstier.ui.history.MatchHistoryContent
import app.chesstier.ui.history.MatchReplayContent
import app.chesstier.ui.history.ReplayReviewState

/**
 * Fixed pictures of the screens that depend on the day (AC-PAR-06, AC-PAR-07): "Hoje" and "Ontem" of the history come from
 * the device's day, so the gate composes them with the day pinned.
 */
internal object GateEngagement {
    private const val DAY_MS = 86_400_000L
    private val today = checkNotNull(epochMillisOfIso("2026-12-24T00:00:00Z")) / DAY_MS
    private val utc = UtcOffset { 0L }
    private const val RUY = "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6"
    private const val SCHOLAR = "1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7#"

    private fun game(id: String, daysAgo: Int, result: String, color: String, opponentId: String?, mode: String, pgn: String, lesson: Int? = null, free: Boolean = false, elo: Int = 600) =
        GameRecord(
            id = id, playedAt = isoTimestamp((today - daysAgo) * DAY_MS + 15 * 3_600_000L), result = result, pgn = pgn, userColor = color,
            engineElo = elo, opponentId = opponentId, free = free, mode = mode, lessonNumber = lesson,
        )

    private val games = listOf(
        game("g1", 0, "1-0", "white", "raffi", "lesson", SCHOLAR, lesson = 13),
        game("g2", 0, "1/2-1/2", "black", null, "free", RUY, free = true, elo = 700),
        game("g3", 1, "1-0", "white", "sarah", "challenge", SCHOLAR),
        game("g4", 1, "0-1", "white", "sarah", "lesson", RUY, lesson = 15),
        game("g5", 9, "0-1", "black", null, "free", "1. f3 e5 2. g4 Qh4#", free = true, elo = 400),
    )

    // As in the app: App wraps every route in ProvidePlayerBoard (the player's board, Clássico by default), and the history and the replay
    // do not override it (AC-LAY-20).
    @Composable
    fun History() = AppPlayerBoard { MatchHistoryContent(MatchHistory.of(games, MatchFilter.ALL, today, utc), onFilter = {}, onOpen = {}, onPlay = {}) }

    @Composable
    fun Replay() = AppPlayerBoard {
        val record = games.first()
        MatchReplayContent(
            checkNotNull(MatchHistory.entryOf(record)), MatchReplay.of(record),
            ReplayReviewState(ReviewAvailability.MOMENTS, moments = 2, withTutor = true), onReview = {}, onRetry = {},
        )
    }
}
