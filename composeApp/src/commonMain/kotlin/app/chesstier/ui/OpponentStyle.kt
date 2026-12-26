package app.chesstier.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import app.chesstier.journey.BoardLooks
import app.chesstier.journey.Opponent
import app.chesstier.journey.OpponentBoard
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.journey.board

/** Opponent of the floor being played; its board and pieces dress every board on screen. */
val LocalOpponent = staticCompositionLocalOf<Opponent> { Roster.all.first() }

/**
 * Board style of [opponent]: pieces from its set, colors from its skin for day or night.
 * Must be called inside the app theme, whose ink colors the board frame.
 */
@Composable
fun rememberOpponentStyle(opponent: Opponent, night: Boolean = isSystemInDarkTheme()): ChessStyle =
    rememberBoardStyle(OpponentBoards.forOpponent(opponent), night)

/** Style for any [board]: the opponent's own or a common set chosen in Options. */
@Composable
fun rememberBoardStyle(board: OpponentBoard, night: Boolean = isSystemInDarkTheme()): ChessStyle {
    val pieces = rememberPieceSet(board.pieces)
    val ink = ChessTier.colors.ink
    return remember(board, night, ink, pieces) { ChessStyles.forOpponent(board, night, ink, pieces) }
}

/** Provides the board every screen wears: the player's, by day or [night] (the system's in the app; screen tests pass the theme they render). Only the tutor exam overrides it (see [BoardLooks.resolve]). */
@Composable
fun ProvidePlayerBoard(preference: app.chesstier.journey.BoardPreference, unlockedTutors: List<String> = emptyList(), night: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    preference.changes.collectAsState().value // observed: a board change restyles what is on screen (#354)
    preference.tutorChanges.collectAsState().value // same for a tutor board (#495)
    val style = rememberBoardStyle(preference.look(unlockedTutors).board(), night)
    androidx.compose.runtime.CompositionLocalProvider(LocalChessStyle provides style, content = content)
}
