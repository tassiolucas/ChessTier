package app.chesstier

import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.rotatePlacement180
import app.chesstier.chess.squaresToArrange
import kotlin.test.Test
import kotlin.test.assertEquals

class ArrangementViewTest {
    private val start = ChessGame.STARTING_PLACEMENT
    private val afterE4E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR"

    @Test
    fun marksSquaresWhereTheChessnutDiffersFromTheExpectedPosition() {
        assertEquals(setOf("e2", "e4", "e7", "e5"), squaresToArrange(start, afterE4E5, BoardOrientation.Normal))
    }

    @Test
    fun marksNothingWhenTheChessnutMatches() {
        assertEquals(emptySet(), squaresToArrange(afterE4E5, afterE4E5, BoardOrientation.Normal))
    }

    @Test
    fun marksNothingWithoutAChessnutReading() {
        assertEquals(emptySet(), squaresToArrange(null, afterE4E5, BoardOrientation.Normal))
    }

    @Test
    fun marksNothingForAMalformedReading() {
        assertEquals(emptySet(), squaresToArrange("8/8", afterE4E5, BoardOrientation.Normal))
    }

    @Test
    fun marksInTheGameReferenceWhenTheBoardIsRotated() {
        // O Chessnut está girado (pretas na fileira 1): a leitura bruta é a inicial girada; as casas saem como o jogo as vê.
        val raw = rotatePlacement180(start)
        assertEquals(setOf("e2", "e4", "e7", "e5"), squaresToArrange(raw, afterE4E5, BoardOrientation.Rotated))
    }
}
