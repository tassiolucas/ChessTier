package app.chesstier

import app.chesstier.coach.writer.SpokenMove
import app.chesstier.coach.writer.SpokenNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpokenMoveTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private fun spoken(fen: String, uci: String) = SpokenMove.parse(fen, uci)!!

    @Test fun plainMoveNamesPieceAndSquare() {
        val m = spoken(start, "g1f3")
        assertEquals("o lance do cavalo para f3", m.lance())
        assertEquals("no lance do cavalo para f3", m.noLance())
        assertEquals("cavalo para f3", m.melhor())
    }

    @Test fun captureSaysCapturingInsteadOfSan() {
        val fen = "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"
        val m = spoken(fen, "e4d5")
        assertEquals("o peão capturando em d5", m.lance())
        assertEquals("na captura do peão em d5", m.noLance())
        assertEquals("peão capturando em d5", m.melhor())
    }

    @Test fun shortCastle() {
        val m = spoken("r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 6 5", "e1g1")
        assertEquals("o roque pequeno", m.lance())
        assertEquals("no roque pequeno", m.noLance())
        assertEquals("roque pequeno", m.melhor())
    }

    @Test fun longCastle() {
        val m = spoken("r3kbnr/pppqpppp/2n5/3p1b2/3P1B2/2N5/PPPQPPPP/R3KBNR w KQkq - 6 5", "e1c1")
        assertEquals("o roque grande", m.lance())
        assertEquals("roque grande", m.melhor())
    }

    @Test fun promotionDoesNotSpeakThePieceLetter() {
        val m = spoken("8/4P3/8/8/8/k7/8/4K3 w - - 0 1", "e7e8q")
        assertEquals("o peão promovendo em e8", m.lance())
        assertEquals("na promoção do peão em e8", m.noLance())
    }

    @Test fun checkAndMateAreNotSpokenAsSymbols() {
        val check = spoken("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8")
        assertEquals("o lance da torre para a8", check.lance())
        val mate = spoken("rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 2", "d8h4")
        assertEquals("o lance da dama para h4", mate.lance())
        assertEquals("dama para h4", mate.melhor())
    }

    @Test fun enPassantIsACapture() {
        val m = spoken("rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3", "e5f6")
        assertEquals("o peão capturando em f6", m.lance())
    }

    @Test fun invalidInputIsNull() {
        assertNull(SpokenMove.parse(start, "e2e5"))
        assertNull(SpokenMove.parse(start, "zz"))
        assertNull(SpokenMove.parse("not a fen", "e2e4"))
    }

    @Test fun numberIsSpokenAsOrdinalOfTheFullMove() {
        assertEquals("no seu primeiro lance", SpokenNumber.of(1, byPlayer = true))
        assertEquals("no seu primeiro lance", SpokenNumber.of(2, byPlayer = true))
        assertEquals("no meu segundo lance", SpokenNumber.of(3, byPlayer = false))
        assertEquals("no seu décimo segundo lance", SpokenNumber.of(23, byPlayer = true))
        assertEquals("no seu vigésimo lance", SpokenNumber.of(40, byPlayer = true))
        assertEquals("no meu trigésimo quinto lance", SpokenNumber.of(69, byPlayer = false))
        assertEquals("no seu centésimo lance", SpokenNumber.of(199, byPlayer = true))
        assertEquals("no seu centésimo décimo lance", SpokenNumber.of(219, byPlayer = true))
        assertEquals("num lance bem avançado da partida", SpokenNumber.of(401, byPlayer = true))
    }
}
