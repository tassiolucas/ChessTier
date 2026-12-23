package app.chesstier.training.learn

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-ACA-21: o porquê em uma linha de até 90 caracteres. */
class WhyLineTest {
    @Test fun shortTextIsKeptWhole() {
        val w = WhyLine.of("Abre o centro e libera o bispo.")
        assertEquals("Abre o centro e libera o bispo.", w.text); assertFalse(w.truncated)
    }

    @Test fun exactlyNinetyCharactersIsNotCut() {
        val s = "a".repeat(89) + "b"
        assertEquals(90, s.length)
        assertFalse(WhyLine.of(s).truncated)
    }

    @Test fun longTextIsCutAtAWholeWordWithAnEllipsisWithinTheLimit() {
        val s = "O peão central ocupa o meio do tabuleiro, abre caminho para o bispo e para a dama e ainda tira espaço do adversário."
        val w = WhyLine.of(s)
        assertTrue(w.truncated); assertTrue(w.text.length <= WhyLine.MAX, "len ${w.text.length}")
        assertTrue(w.text.endsWith("…"))
        val body = w.text.removeSuffix("…")
        assertTrue(s.startsWith(body)); assertTrue(s[body.length] == ' ', "corta em palavra inteira")
    }

    @Test fun punctuationBeforeTheCutDoesNotStayNextToTheEllipsis() {
        val w = WhyLine.of("Abre o centro, libera o bispo da casa clara, prepara o roque curto e ainda ameaça o peão de e5 sem demora.")
        assertTrue(w.truncated); assertFalse(w.text.contains(",…")); assertTrue(w.text.length <= 90)
    }

    @Test fun aWordLongerThanTheLimitIsCutHard() {
        val w = WhyLine.of("x".repeat(200))
        assertTrue(w.truncated); assertEquals(90, w.text.length); assertTrue(w.text.endsWith("…"))
    }
}
