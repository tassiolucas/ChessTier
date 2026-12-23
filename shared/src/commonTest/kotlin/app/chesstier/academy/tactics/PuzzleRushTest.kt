package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleAttempt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-TRE-31 (#978): a corrida de 3 minutos e 3 vidas, com relógio injetável. */
class PuzzleRushTest {
    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private fun pos(id: String, rating: Int = 1000) = LessonPosition(id, fen, listOf("a1a8"), rating, setOf("backRankMate"))
    private val right = Move.fromUci("a1a8")!!
    private val wrong = Move.fromUci("a1a7")!!
    private var now = 1_000L
    private fun rush(n: Int = 6, onMiss: (String, String, Set<String>) -> Unit = { _, _, _ -> }) = PuzzleRush((1..n).map { pos("p$it") }, { now }, onMiss = onMiss)

    @Test fun startsWithThreeMinutesThreeLivesAndNoScore() {
        val r = rush()
        assertEquals(180_000L, r.remainingMs); assertEquals(3, r.livesLeft); assertEquals(0, r.score); assertNull(r.end)
        assertEquals("p1", r.current?.puzzle?.id)
    }

    @Test fun eachSolvedPuzzleScoresTenPlusFivePerStreakAndMovesOn() {
        val r = rush()
        assertEquals(PuzzleAttempt.Correct(null, true), r.attempt(right)); assertEquals(10, r.score)
        r.attempt(right); assertEquals(25, r.score)
        r.attempt(right); assertEquals(45, r.score)
        assertEquals(3, r.solved); assertEquals("p4", r.current?.puzzle?.id); assertEquals(3, r.combo.streak)
    }

    @Test fun theStreakBonusStopsAtTwentyFive() {
        val r = rush(10)
        repeat(8) { r.attempt(right) }
        assertEquals(listOf(10, 15, 20, 25, 30, 35, 35, 35).sum(), r.score)
    }

    @Test fun aWrongMoveCostsALifeSkipsThePuzzleAndBreaksTheStreak() {
        val misses = mutableListOf<String>()
        val r = rush(onMiss = { f, b, _ -> misses += "$f $b" })
        r.attempt(right)
        assertEquals(PuzzleAttempt.Wrong, r.attempt(wrong))
        assertEquals(2, r.livesLeft); assertEquals(0, r.combo.streak); assertEquals("p3", r.current?.puzzle?.id)
        assertEquals(listOf("$fen a1a8"), misses)
        r.attempt(right); assertEquals(10 + 10, r.score, "a sequência recomeça: só os 10 de base")
    }

    @Test fun theThirdMistakeEndsTheRunAndNothingCountsAfterwards() {
        val r = rush()
        r.attempt(right); repeat(3) { r.attempt(wrong) }
        assertEquals(RushEnd.LIVES, r.end); assertEquals(0, r.livesLeft); assertNull(r.current)
        assertEquals(PuzzleAttempt.Illegal, r.attempt(right)); assertEquals(10, r.score)
    }

    @Test fun theClockEndsTheRunExactlyAtThreeMinutes() {
        val r = rush()
        now += 179_999
        assertEquals(1L, r.remainingMs); assertEquals(PuzzleAttempt.Correct(null, true), r.attempt(right))
        now += 1
        assertEquals(0L, r.remainingMs)
        assertEquals(PuzzleAttempt.Illegal, r.attempt(right)); assertEquals(10, r.score)
        assertEquals(RushEnd.TIME, r.poll()); assertNull(r.current)
    }

    @Test fun runningOutOfPuzzlesEndsTheRun() {
        val r = rush(2)
        r.attempt(right); r.attempt(right)
        assertEquals(RushEnd.EMPTY, r.end); assertEquals(20 + 5, r.score)
    }

    @Test fun theFirstReasonToEndIsTheOneKept() {
        val r = rush()
        repeat(3) { r.attempt(wrong) }
        now += 400_000
        assertEquals(RushEnd.LIVES, r.poll())
    }

    @Test fun aRestoredRunKeepsScoreLivesPuzzleAndTheOriginalClock() {
        val pool = (1..6).map { pos("p$it") }
        val r = PuzzleRush(pool, { now })
        r.attempt(right); r.attempt(right); r.attempt(wrong)
        now += 60_000
        val back = assertNotNull(PuzzleRush.restore(r.snapshot, pool, { now }))
        assertEquals(r.score, back.score); assertEquals(r.livesLeft, back.livesLeft); assertEquals(r.current?.puzzle?.id, back.current?.puzzle?.id)
        assertEquals(120_000L, back.remainingMs, "o relógio não reinicia")
        back.attempt(right); assertEquals(r.score + 10, back.score)
    }

    @Test fun aRestoredRunThatTimedOutWhileAwayIsOverWithItsScore() {
        val pool = (1..6).map { pos("p$it") }
        val r = PuzzleRush(pool, { now }); r.attempt(right)
        now += 200_000
        val back = assertNotNull(PuzzleRush.restore(r.snapshot, pool, { now }))
        assertEquals(10, back.score); assertEquals(RushEnd.TIME, back.poll())
    }

    @Test fun anUnreadableOrStaleSnapshotRestoresNothing() {
        val pool = (1..3).map { pos("p$it") }
        assertNull(PuzzleRush.restore("lixo", pool, { now }))
        assertNull(PuzzleRush.restore(PuzzleRush(pool, { now }).snapshot, emptyList(), { now }))
    }

    @Test fun pointsAreTenPlusFivePerStreakUpToTwentyFive() {
        assertEquals(listOf(10, 15, 20, 25, 30, 35, 35), (0..6).map { RushScore.points(it) })
        assertTrue(RushScore.points(100) == 35)
    }
}
