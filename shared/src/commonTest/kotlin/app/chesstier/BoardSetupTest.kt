package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.differingSquares
import app.chesstier.chess.nearestStartingPlacement
import app.chesstier.chess.rotatePlacement180
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoardSetupTest {
    private val start = ChessGame.STARTING_PLACEMENT
    private val rotatedStart = rotatePlacement180(start)

    @Test
    fun differingSquaresListsMissingExtraAndWrongPieces() {
        // Fim do mate do louco: f3, g4, e5 e Dh4 fora do lugar em relação à posição inicial.
        val foolsMate = "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR"
        assertEquals(setOf("d8", "e7", "e5", "h4", "f2", "f3", "g2", "g4"), differingSquares(foolsMate, start))
        assertEquals(emptySet(), differingSquares(start, start))
    }

    @Test
    fun differingSquaresRejectsMalformedPlacement() {
        assertNull(differingSquares("8/8", start))
    }

    @Test
    fun nearestStartingPlacementFollowsTheSideTheUserSetUp() {
        assertEquals(start, nearestStartingPlacement(start))
        assertEquals(rotatedStart, nearestStartingPlacement(rotatedStart))
        // Pretas do lado do jogador, faltando só um peão: o alvo continua sendo a posição girada.
        val rotatedMissingPawn = rotatedStart.replaceFirst("PPPPPPPP", "PPPPPPP1")
        assertEquals(rotatedStart, nearestStartingPlacement(rotatedMissingPawn))
        // Tabuleiro vazio: empate, fica a posição normal.
        assertEquals(start, nearestStartingPlacement("8/8/8/8/8/8/8/8"))
    }
}
