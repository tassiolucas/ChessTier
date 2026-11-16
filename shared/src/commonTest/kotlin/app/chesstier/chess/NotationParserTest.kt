package app.chesstier.chess

import kotlin.test.Test
import kotlin.test.assertEquals

class NotationParserTest {
    private fun moves(text: String) = NotationParser.parse(text).filter { it.kind == NotationKind.Move }.map { it.text }
    private fun numbers(text: String) = NotationParser.parse(text).filter { it.kind == NotationKind.MoveNumber }.map { it.text }

    @Test fun highlightsPieceMovesCapturesCastlingPromotionAndChecks() {
        assertEquals(listOf("Cf3", "exd5", "O-O", "O-O-O", "e8=D", "Bxc3+", "Dh5#", "Cfd7"), moves("Cf3 exd5 O-O O-O-O e8=D Bxc3+ Dh5# Cfd7"))
    }

    @Test fun highlightsMovesAndNumbersInRunningText() {
        val text = "Depois de 4. e5 Cfd7 as pretas jogam ...c5 e as brancas Cf3."
        assertEquals(listOf("e5", "Cfd7", "c5", "Cf3"), moves(text))
        assertEquals(listOf("4.", "..."), numbers(text))
    }

    @Test fun spansPointToTheTokenInTheText() {
        val text = "jogue Cf3 agora"
        val span = NotationParser.parse(text).single()
        assertEquals("Cf3", text.substring(span.start, span.end))
    }

    @Test fun commonWordsAreNotMoves() {
        assertEquals(emptyList(), NotationParser.parse("a casa de e da Dama, de Bispo e Cavalo, Torre B2 C3 a1b2x"))
    }

    @Test fun squaresInsideWordsAreNotHighlighted() {
        assertEquals(emptyList(), moves("rede4 abc5d e4x"))
    }

    @Test fun squareAloneIsHighlighted() {
        assertEquals(listOf("e5", "d4"), moves("controle e5 e d4."))
    }

    @Test fun numbersNeedTheDot() {
        assertEquals(listOf("4.", "12..."), numbers("4. e5 12...c5 e 3 peças em 2024"))
    }
}
