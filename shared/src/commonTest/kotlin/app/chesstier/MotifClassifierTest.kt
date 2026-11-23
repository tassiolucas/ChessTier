package app.chesstier

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.insight.Motif
import app.chesstier.insight.MotifClassifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MotifClassifierTest {
    private val forkFen = "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1"
    private val pinFen = "4k3/8/2n5/8/8/8/8/4KB2 w - - 0 1"

    @Test fun classifiesTheMovePlayed() {
        assertEquals(Motif.FORK, MotifClassifier.classify(forkFen, "b5c7")?.motif)
        assertEquals(Motif.PIN, MotifClassifier.classify(pinFen, "f1b5")?.motif)
        assertEquals(Motif.SKEWER, MotifClassifier.classify("4q3/8/8/4k3/8/8/8/R6K w - - 0 1", "a1e1")?.motif)
        assertEquals(Motif.DISCOVERED, MotifClassifier.classify("4k3/6q1/8/8/3N4/8/1B6/4K3 w - - 0 1", "d4b5")?.motif)
        assertEquals(Motif.HANGING, MotifClassifier.classify("4k3/8/8/8/4n3/2N5/8/4K3 w - - 0 1", "c3e4")?.motif)
    }

    @Test fun quietOrIllegalMoveHasNoMotif() {
        assertNull(MotifClassifier.classify(pinFen, "f1d3"))
        assertNull(MotifClassifier.classify(pinFen, "a1a8")) // ilegal: sem peça
        assertNull(MotifClassifier.classify(pinFen, "lixo"))
    }

    @Test fun motifIsConfirmedWhenItIsInTheFirstTwoPlies() {
        val first = MotifClassifier.confirm(forkFen, Line(Eval(cp = 300), listOf("b5c7", "e8d7")))
        assertEquals(Motif.FORK, first?.motif)
        assertEquals(0, first?.pvIndex)
        assertTrue(first!!.byMover)
    }

    @Test fun pinOutsideTheFirstTwoPliesIsNotConfirmed() {
        // O detector marca Bb5, mas o motor só o joga no 3º meio-lance da linha.
        val line = Line(Eval(cp = 50), listOf("e1d2", "e8d7", "f1b5"))
        assertEquals(Motif.PIN, MotifClassifier.classify(pinFen, "f1b5")?.motif)
        assertNull(MotifClassifier.confirm(pinFen, line))
    }

    @Test fun pvIndexMarksTheOpponentReply() {
        // Pretas jogam; a resposta das brancas (índice 1) é o garfo.
        val fen = "r3k3/7p/8/1N6/8/8/8/4K3 b - - 0 1"
        val hit = MotifClassifier.confirm(fen, Line(Eval(cp = 0), listOf("h7h6", "b5c7")))
        assertEquals(Motif.FORK, hit?.motif)
        assertEquals(1, hit?.pvIndex)
        assertTrue(!hit!!.byMover)
    }

    @Test fun mateInThreeOrLessWinsOverOtherMotifs() {
        val line = Line(Eval(mate = 2), listOf("b5c7", "e8d7", "c7a8"))
        val hit = MotifClassifier.confirm(forkFen, line)
        assertEquals(Motif.MATE_IN_N, hit?.motif)
        assertEquals(2, hit?.mateIn)
    }

    @Test fun mateInFourOrAgainstTheMoverIsIgnored() {
        assertEquals(Motif.FORK, MotifClassifier.confirm(forkFen, Line(Eval(mate = 4), listOf("b5c7")))?.motif)
        assertEquals(Motif.FORK, MotifClassifier.confirm(forkFen, Line(Eval(mate = -2), listOf("b5c7")))?.motif)
    }

    @Test fun blackMoverUsesItsOwnSideOfTheMateScore() {
        val fen = "4k3/8/8/8/8/8/5q2/7K b - - 0 1" // pretas jogam; mate das pretas = -N na ótica das brancas
        assertEquals(1, MotifClassifier.confirm(fen, Line(Eval(mate = -1), listOf("f2g2")))?.mateIn)
    }
}
