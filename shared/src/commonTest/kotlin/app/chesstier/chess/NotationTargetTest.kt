package app.chesstier.chess

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotationTargetTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    // 1. e4 e5 2. Cf3 Cc6 3. Bc4 Cf6 (white to move): f7 is attacked by Bc4.
    private val italian = "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4"

    @Test fun bareSquareFlashesTheSquare() =
        assertEquals(NotationFocus.Square("f7"), NotationTarget.resolve("f7", italian))

    @Test fun squareWithoutAPositionStillFlashes() =
        assertEquals(NotationFocus.Square("e4"), NotationTarget.resolve("e4", null))

    @Test fun pieceMoveInPortugueseBecomesAnArrow() =
        assertEquals(NotationFocus.Move("g1", "f3"), NotationTarget.resolve("Cf3", start))

    @Test fun captureWithCheckMarkBecomesAnArrow() =
        assertEquals(NotationFocus.Move("c4", "f7"), NotationTarget.resolve("Bxf7+", italian))

    @Test fun portugueseKingAndQueenLettersAreMapped() {
        assertEquals(NotationFocus.Move("e1", "g1"), NotationTarget.resolve("O-O", italian))
        assertEquals(NotationFocus.Move("d1", "e2"), NotationTarget.resolve("De2", italian))
    }

    @Test fun moveOfTheSideThatJustMovedStillResolves() =
        assertEquals(NotationFocus.Move("f6", "e4"), NotationTarget.resolve("Cxe4", italian))

    @Test fun moveThatIsNotLegalHereHasNoFocus() = assertNull(NotationTarget.resolve("Cf5", start))

    @Test fun nonNotationHasNoFocus() = assertNull(NotationTarget.resolve("xyz", start))
}
