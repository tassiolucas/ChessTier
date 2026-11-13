package app.chesstier.match

import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchUiStateTest {
    private val afterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"

    private fun state(userColor: PlayerColor, fen: String?, active: Boolean = true) =
        MatchUiState.of(2, "Raffi", userColor, active, fen, whiteMs = 600_000, blackMs = 541_900, moves = listOf("e4"))

    @Test fun thinkingWhileOpponentToMove() {
        val s = state(PlayerColor.WHITE, afterE4)
        assertEquals(MatchPose.Thinking, s.pose)
        assertFalse(s.yourTurn)
        assertTrue(s.opponentClockRunning)
        assertFalse(s.userClockRunning)
    }

    @Test fun idleOnUserTurnAndBackFromThinking() {
        assertEquals(MatchPose.Idle, state(PlayerColor.WHITE, ChessGame.STARTING_FEN).pose)
        assertEquals(MatchPose.Thinking, state(PlayerColor.WHITE, afterE4).pose)
        assertEquals(MatchPose.Idle, state(PlayerColor.BLACK, afterE4).pose)
        assertTrue(state(PlayerColor.BLACK, afterE4).yourTurn)
    }

    @Test fun idleAndNoRunningClockWhenGameIsNotActive() {
        val s = state(PlayerColor.WHITE, afterE4, active = false)
        assertEquals(MatchPose.Idle, s.pose)
        assertNull(s.runningSide)
        assertFalse(s.userClockRunning || s.opponentClockRunning)
    }

    @Test fun badFenIsIdle() {
        assertEquals(MatchPose.Idle, state(PlayerColor.WHITE, "garbage").pose)
        assertEquals(MatchPose.Idle, state(PlayerColor.WHITE, null).pose)
    }

    @Test fun clocksFollowTheUserColorAndClampNegatives() {
        val white = state(PlayerColor.WHITE, afterE4)
        assertEquals(600, white.userClockSeconds)
        assertEquals(541, white.opponentClockSeconds)
        val black = state(PlayerColor.BLACK, afterE4)
        assertEquals(541, black.userClockSeconds)
        assertEquals(0, MatchUiState.of(1, "S", PlayerColor.WHITE, true, afterE4, -5, 0, emptyList()).userClockSeconds)
    }

    @Test fun cursorNavigationNeverLeavesTheRange() {
        val live = HistoryCursor(moveCount = 4)
        assertTrue(live.isLive)
        assertEquals(4, live.shownPly)
        val back = live.navigateTo(1)
        assertFalse(back.isLive)
        assertEquals(1, back.shownPly)
        assertEquals(0, live.navigateTo(-3).shownPly)
        assertTrue(back.navigateTo(4).isLive)
        assertTrue(back.navigateTo(99).isLive)
        assertFailsWith<IllegalArgumentException> { HistoryCursor(3, viewed = 3) }
    }

    @Test fun nextMoveReturnsToLive() {
        val viewing = HistoryCursor(4).navigateTo(2)
        assertEquals(viewing, viewing.withMoveCount(4))
        val after = viewing.withMoveCount(5)
        assertTrue(after.isLive)
        assertEquals(5, after.shownPly)
        assertTrue(viewing.withMoveCount(3).isLive)
    }

    @Test fun placementAtPlyReplaysWithoutTouchingTheGame() {
        val moves = listOf("e4", "e5", "Nf3")
        assertEquals(ChessGame.STARTING_PLACEMENT, placementAtPly(moves, 0))
        assertEquals("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR", placementAtPly(moves, 1))
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R", placementAtPly(moves, 3))
        assertEquals(placementAtPly(moves, 3), placementAtPly(moves, 99))
        assertNull(placementAtPly(listOf("e4", "zz"), 2))
    }

    @Test fun reviewHidesLiveGameChrome() {
        val live = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, false, ChessGame.STARTING_FEN, 600_000, 600_000, emptyList())
        assertTrue(live.showClocks && live.showMoveBar)
        val review = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, false, ChessGame.STARTING_FEN, 600_000, 600_000, emptyList(), reviewing = true)
        assertFalse(review.showClocks)
        assertFalse(review.showMoveBar)
    }
}
