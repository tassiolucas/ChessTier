package app.chesster

import app.chesster.chess.algebraicTokens
import app.chesster.chess.formatAlgebraic
import app.chesster.chess.placementAfterPlies
import app.chesster.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals

class AlgebraicNotationTest {
    @Test
    fun numbersPairsAndPieceLetters() {
        val moves = listOf("e2e4", "e7e5", "g1f3")
        assertEquals("1. e4 e5 2. Nf3", formatAlgebraic(moves))
        assertEquals(listOf("e4", "e5", "Nf3"), algebraicTokens(moves).map { it.san })
    }

    @Test
    fun pawnCaptureUsesFile() {
        val moves = listOf("e2e4", "d7d5", "e4d5")
        assertEquals("exd5", algebraicTokens(moves).last().san)
    }

    @Test
    fun reviewStopsAtChosenPly() {
        val moves = listOf("e2e4", "e7e5")
        val afterOne = placementAfterPlies(moves, 1)
        val game = ChessGame()
        game.applyMove(app.chesster.chess.Move("e2", "e4"))
        assertEquals(game.placement, afterOne)
        assertEquals(ChessGame.STARTING_PLACEMENT, placementAfterPlies(moves, 0))
    }
}
