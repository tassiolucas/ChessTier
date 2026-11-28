package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.insight.Concept
import app.chesstier.insight.Concept.*
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-AUL-35: partida que não começa da posição inicial (lição de partida, "jogar a partir daqui", trilha) não marca
 * conceito da trilha de abertura. Cada caso prova primeiro que o mesmo lance marca da posição inicial (a entrada é sensível).
 */
class OpeningFromFenTest {
    /** Meio-jogo com peças ainda nas casas de origem: o lance só "parece" de abertura. */
    private val midgame = "r1bq1rk1/pp3ppp/2n1pn2/2pp4/3P4/2N2N2/PP2PPPP/R1BQKB1R w KQ - 0 1"
    private val midgameCastle = "r1bq1rk1/pp3ppp/2n1pn2/2pp4/3P4/2N1PN2/PP2BPPP/R1BQK2R w KQ - 0 1"

    private fun concepts(fen: String, uci: String, moves: List<String>? = null, startFen: String?): Set<Concept> =
        InsightBuilder.build(fen, uci, movesUci = moves, startFen = startFen).concepts.map { it.concept }.toSet()

    private fun assertOnlyFromStart(concept: Concept, fen: String, uci: String, moves: List<String>? = null) {
        assertTrue(concept in concepts(fen, uci, moves, startFen = null), "$concept esperado sem startFen em $uci")
        assertTrue(concept in concepts(fen, uci, moves, startFen = ChessGame.STARTING_FEN), "$concept esperado com startFen = posição inicial")
        assertTrue(concept !in concepts(fen, uci, moves, startFen = fen), "$concept não deve marcar em partida iniciada de $fen")
    }

    @Test fun developsMinorIgnoresGamesStartedFromFen_ACAUL35() = assertOnlyFromStart(DEVELOPS_MINOR, midgame, "c1d2")
    @Test fun controlsCenterIgnoresGamesStartedFromFen_ACAUL35() = assertOnlyFromStart(CONTROLS_CENTER, midgame, "f3e5")
    @Test fun castlesIgnoresGamesStartedFromFen_ACAUL35() = assertOnlyFromStart(CASTLES, midgameCastle, "e1g1")
    @Test fun earlyQueenIgnoresGamesStartedFromFen_ACAUL35() = assertOnlyFromStart(EARLY_QUEEN, midgame, "d1d2")
    @Test fun samePieceTwiceIgnoresGamesStartedFromFen_ACAUL35() =
        assertOnlyFromStart(SAME_PIECE_TWICE, midgameCastle, "e2d3", moves = listOf("f1e2", "d7d6", "e2d3"))
    @Test fun bookOpeningIgnoresGamesStartedFromFen_ACAUL35() = assertOnlyFromStart(BOOK_OPENING, midgame, "e2e4", moves = listOf("e2e4"))

    @Test fun noOpeningConceptAtAllFromMidgameFen_ACAUL35() {
        val opening = Concept.entries.filter { it.category == Concept.Category.OPENING }.toSet()
        val found = concepts(midgame, "c1d2", startFen = midgame)
        assertEquals(emptySet(), found intersect opening)
    }
}
