package app.chesstier.history

import app.chesstier.data.GameRecord
import app.chesstier.engagement.UtcOffset
import app.chesstier.platform.CivilDate
import app.chesstier.platform.epochMillisOfIso
import app.chesstier.platform.isoTimestamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-PAR-06: the history lists every finished game with its result, who it was against, when, and the numbers of the header. */
class MatchHistoryTest {
    private val utc = UtcOffset { 0L }
    private val dayMs = 86_400_000L

    /** 2026-12-24 in days since the epoch. */
    private val today = checkNotNull(epochMillisOfIso("2026-12-24T00:00:00Z")) / dayMs

    private fun game(
        result: String, daysAgo: Int = 0, color: String = "white", opponentId: String? = null, free: Boolean = false,
        mode: String? = null, pgn: String = "1. e4 e5 2. Nf3 Nc6 3. Bc4", id: String = "g-$result-$daysAgo-$color",
    ) = GameRecord(
        id = id, playedAt = isoTimestamp((today - daysAgo) * dayMs + 12 * 3_600_000L), result = result, pgn = pgn,
        userColor = color, opponentId = opponentId, free = free, mode = mode,
    )

    private fun history(records: List<GameRecord>, filter: MatchFilter = MatchFilter.ALL) = MatchHistory.of(records, filter, today, utc)

    @Test
    fun `no finished game is the never played state`() {
        val state = history(emptyList())
        assertTrue(state.neverPlayed)
        assertFalse(state.filteredOut)
        assertEquals(MatchStats(0, 0, 0, 0, 0, 0), state.stats)
        assertEquals(0, state.stats.scorePercent)
    }

    @Test
    fun `the result is read from the player's side of the board`() {
        val entries = listOf(game("1-0"), game("1-0", color = "black"), game("0-1", color = "black"), game("1/2-1/2")).map { checkNotNull(MatchHistory.entryOf(it)) }
        assertEquals(listOf(MatchOutcome.WIN, MatchOutcome.LOSS, MatchOutcome.WIN, MatchOutcome.DRAW), entries.map { it.outcome })
        assertEquals(listOf(true, false, false, true), entries.map { it.playedWhite })
    }

    @Test
    fun `a game that never ended is left out of the list and of the numbers`() {
        val state = history(listOf(game("1-0"), game("*"), game("")))
        assertEquals(1, state.stats.total)
        assertEquals(1, state.shown)
        assertNull(MatchHistory.entryOf(game("*")))
    }

    @Test
    fun `header counts wins draws losses and the chess score`() {
        // newest first: W W L D W
        val state = history(listOf(game("1-0", 0), game("1-0", 1), game("0-1", 2), game("1/2-1/2", 3), game("1-0", 4)))
        assertEquals(MatchStats(total = 5, wins = 3, draws = 1, losses = 1, winStreak = 2, bestWinStreak = 2), state.stats)
        assertEquals(70, state.stats.scorePercent) // 3,5 de 5
        assertEquals(5, state.stats.count(MatchFilter.ALL))
        assertEquals(3, state.stats.count(MatchFilter.WINS))
        assertEquals(1, state.stats.count(MatchFilter.DRAWS))
        assertEquals(1, state.stats.count(MatchFilter.LOSSES))
    }

    @Test
    fun `the current win streak stops at the newest game that was not a win and the best one survives it`() {
        // newest first: L W W W D W
        val stats = history(listOf(game("0-1", 0), game("1-0", 1), game("1-0", 2), game("1-0", 3), game("1/2-1/2", 4), game("1-0", 5))).stats
        assertEquals(0, stats.winStreak)
        assertEquals(3, stats.bestWinStreak)
        assertFalse(stats.onRecordStreak)
    }

    @Test
    fun `a run that equals the record is celebrated only when it is a real run`() {
        assertTrue(history(listOf(game("1-0", 0), game("1-0", 1), game("0-1", 2))).stats.onRecordStreak)
        assertFalse(history(listOf(game("1-0", 0), game("0-1", 1))).stats.onRecordStreak) // 1 vitória não é sequência
    }

    @Test
    fun `the filter changes the list and never the header`() {
        val records = listOf(game("1-0", 0), game("0-1", 0, id = "loss-today"), game("1/2-1/2", 1), game("1-0", 2))
        val all = history(records)
        val losses = history(records, MatchFilter.LOSSES)
        assertEquals(all.stats, losses.stats)
        assertEquals(listOf("loss-today"), losses.groups.flatMap { it.entries }.map { it.id })
        assertEquals(2, history(records, MatchFilter.WINS).shown)
        assertEquals(1, history(records, MatchFilter.DRAWS).shown)
    }

    @Test
    fun `a filter with no game says so instead of looking like an empty history`() {
        val state = history(listOf(game("1-0")), MatchFilter.DRAWS)
        assertTrue(state.filteredOut)
        assertFalse(state.neverPlayed)
    }

    @Test
    fun `games are grouped by local day, newest first, with today and yesterday named`() {
        val state = history(listOf(game("1-0", 0, id = "a"), game("0-1", 0, id = "b"), game("1-0", 1, id = "c"), game("1-0", 5, id = "d")))
        assertEquals(listOf(MatchDay.Today, MatchDay.Yesterday, MatchDay.OnDate(CivilDate(2026, 12, 19), sameYear = true)), state.groups.map { it.day })
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("d")), state.groups.map { g -> g.entries.map { it.id } })
    }

    @Test
    fun `a game of another year asks for the year`() {
        val state = history(listOf(game("1-0", 400)))
        val day = state.groups.single().day as MatchDay.OnDate
        assertFalse(day.sameYear)
        assertEquals(2025, day.date.year)
    }

    @Test
    fun `the day follows the device zone, not UTC`() {
        // 01:30 UTC on the 24th is still the 23rd in São Paulo (UTC-3).
        val record = game("1-0").copy(playedAt = "2026-12-24T01:30:00Z")
        val saoPaulo = UtcOffset { -3 * 3_600_000L }
        assertEquals(MatchDay.Yesterday, MatchHistory.of(listOf(record), MatchFilter.ALL, today, saoPaulo).groups.single().day)
        assertEquals(MatchDay.Today, MatchHistory.of(listOf(record), MatchFilter.ALL, today, utc).groups.single().day)
    }

    @Test
    fun `an unreadable date falls back to the clock in the app's own id, else the day is unknown`() {
        val fromId = game("1-0").copy(playedAt = "ontem", id = "${today * dayMs + 3_600_000L}-4242")
        assertEquals(MatchDay.Today, history(listOf(fromId)).groups.single().day)
        val seed = game("1-0").copy(playedAt = "", id = "debug-seed-game")
        assertEquals(MatchDay.Unknown, history(listOf(seed)).groups.single().day)
    }

    @Test
    fun `moves count both sides, as the move bar of the replay does (AC-PAR-15)`() {
        assertEquals(5, checkNotNull(MatchHistory.entryOf(game("1-0", pgn = "1. e4 e5 2. Nf3 Nc6 3. Bc4 1-0"))).moves)
        assertEquals(4, checkNotNull(MatchHistory.entryOf(game("0-1", pgn = "[Event \"ChessTier\"]\n\n1. f3 e5 2. g4 Qh4# 0-1"))).moves)
    }

    @Test
    fun `the tutor across the board comes from the roster and an unknown id is the plain engine`() {
        assertEquals("Raffi", checkNotNull(MatchHistory.entryOf(game("1-0", opponentId = "raffi"))).opponent?.name)
        assertNull(checkNotNull(MatchHistory.entryOf(game("1-0", opponentId = "ninguem"))).opponent)
        assertNull(checkNotNull(MatchHistory.entryOf(game("1-0"))).opponent)
    }

    @Test
    fun `the kind is the saved mode, and older saves only tell free from journey`() {
        fun kind(record: GameRecord) = checkNotNull(MatchHistory.entryOf(record)).kind
        assertEquals(MatchKind.CHALLENGE, kind(game("1-0", mode = "challenge", opponentId = "sarah")))
        assertEquals(MatchKind.LESSON, kind(game("1-0", mode = "lesson", opponentId = "sarah")))
        assertEquals(MatchKind.FREE, kind(game("1-0", free = true)))
        assertEquals(MatchKind.JOURNEY, kind(game("1-0", opponentId = "sarah")))
        assertEquals(MatchKind.FREE, kind(game("1-0", free = true, mode = "modo-de-outra-versao")))
    }

    @Test
    fun `blank end reasons and non positive lesson numbers are dropped at the boundary`() {
        val entry = checkNotNull(MatchHistory.entryOf(game("1-0").copy(endReason = "  ", lessonNumber = 0)))
        assertNull(entry.endReason)
        assertNull(entry.lessonNumber)
        assertEquals("xeque-mate", checkNotNull(MatchHistory.entryOf(game("1-0").copy(endReason = " xeque-mate "))).endReason)
    }
}
