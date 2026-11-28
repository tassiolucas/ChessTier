package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.replayMoves
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.priorExchangeBalance
import app.chesstier.insight.winsPieceFree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Bordas do saldo da troca (#47): onde a regra deve continuar dizendo "peça solta" e onde deve calar. */
class ExchangeBalanceEdgeCasesTest {
    private fun concepts(line: String, quality: MoveQuality = MoveQuality.GOOD): Set<Concept> {
        val moves = line.split(' ')
        val before = requireNotNull(replayMoves(moves.dropLast(1))) { "linha ilegal: $line" }.game.fen()
        return InsightBuilder.build(before, moves.last(), quality = quality, movesUci = moves).concepts.map { it.concept }.toSet()
    }

    @Test fun lostPawnThenWonUndefendedKnightIsARealGain() {
        // 1.e4 Nf6 2.Nc3 Nxe4 3.Nxe4: o preto levou um peão e perdeu o cavalo; o cavalo estava solto, o ganho é real (+200).
        assertTrue(Concept.CAPTURES_HANGING in concepts("e2e4 g8f6 b1c3 f6e4 c3e4"))
        // ...e quem jogou 2...Nxe4 deixou o cavalo pendurado.
        assertTrue(Concept.HANGS_PIECE in concepts("e2e4 g8f6 b1c3 f6e4", MoveQuality.MISTAKE))
    }

    @Test fun takingAPawnWithAnUndefendedKnightThatIsRecapturedByKnightIsAGain() {
        // 3.Nxe5?? Nxe5: o cavalo branco levou um peão e foi tomado de graça pelo cavalo preto.
        assertTrue(Concept.CAPTURES_HANGING in concepts("e2e4 e7e5 g1f3 b8c6 f3e5 c6e5"))
        assertTrue(Concept.HANGS_PIECE in concepts("e2e4 e7e5 g1f3 b8c6 f3e5", MoveQuality.MISTAKE))
    }

    @Test fun anEarlierTradeOnAnotherSquareDoesNotHideALoosePiece() {
        // Troca em d5 e, em seguida, dama solta em g4 tomada por c8: continua sendo peça solta.
        assertTrue(Concept.CAPTURES_HANGING in concepts("e2e4 d7d5 e4d5 d8d5 d1g4 c8g4"))
        // A cadeia só conta capturas consecutivas na mesma casa.
        assertEquals(0, priorExchangeBalance("e2e4 d7d5 e4d5 d8d5 b1c3 d5a5".split(' '), "d5"))
        assertEquals(0, priorExchangeBalance("e2e4 d7d5 e4d5 d8d5 b1c3".split(' '), "d5"))
        assertEquals(0, priorExchangeBalance("e2e4 d7d5".split(' '), "d5"))
    }

    @Test fun chainBalanceIsFromTheViewOfTheNextCapturer() {
        // 3.d4 exd4 4.Nxd4 Nxd4: para quem captura em d4 agora (brancas), as pretas levaram um cavalo (-300),
        // as brancas levaram um peão (+100) e as pretas, antes, um peão (-100).
        val line = "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 c6d4".split(' ')
        assertEquals(-300 + 100 - 100, priorExchangeBalance(line, "d4"))
    }

    @Test fun thresholdPinsTheExchangeLimit() {
        // Torre por cavalo (+200) conta como ganho; torre por bispo (+180, troca de qualidade) não.
        assertTrue(winsPieceFree(seeGain = 500, target = 500, prior = -300))
        assertFalse(winsPieceFree(seeGain = 500, target = 500, prior = -320))
        // Peão grátis e peça grátis sem histórico passam; peão por peão não.
        assertTrue(winsPieceFree(100, 100, 0))
        assertTrue(winsPieceFree(300, 300, 0))
        assertFalse(winsPieceFree(100, 100, -100))
        // Peça defendida (SEE abaixo do valor) nunca é solta, mesmo com saldo a favor.
        assertFalse(winsPieceFree(seeGain = 0, target = 300, prior = 300))
    }

    @Test fun anEqualQueenTradeIsNotAFreePiece() {
        // 3.Dxf6 gxf6 (#627): a dama levou a dama e foi tomada; troca igual, nada foi de graça, nem na recaptura.
        val trade = "e2e4 e7e5 d1f3 d8f6 f3f6"
        assertFalse(Concept.HANGS_PIECE in concepts(trade, MoveQuality.INACCURACY), "Dxf6")
        assertFalse(Concept.HANGS_PIECE in concepts("$trade g7f6", MoveQuality.INACCURACY), "gxf6")
        assertFalse(Concept.HANGS_PIECE in concepts("$trade g7f6", MoveQuality.MISTAKE), "gxf6 como erro")
    }
}
