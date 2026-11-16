package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun ficha(pgn: String, variations: List<FichaLine> = emptyList()) =
    Ficha("t", "C50", "Italiana", FichaSide.WHITE, 1, 2, pgn, "why", listOf("p"), listOf("p"), "s", variations)

private fun mv(uci: String) = Move(uci.substring(0, 2), uci.substring(2, 4), uci.getOrNull(4))

class LineTrainerTest {
    private val main = "e4 e5 Nf3 Nc6 Bc4"

    @Test fun playerMoveOnTheLineIsAcceptedAndTheAppReplies() {
        val t = assertNotNull(LineTrainer.of(ficha(main), FichaSide.WHITE))
        assertNull(t.appMove()) // white moves first, the app waits
        assertEquals(TrainStep.Accepted("e5", finished = false), t.play(mv("e2e4")))
        assertEquals(TrainStep.Accepted("Nc6", finished = false), t.play(mv("g1f3")))
    }

    @Test fun moveOffTheLineIsRejectedWithWhatTheLinePlays() {
        val t = assertNotNull(LineTrainer.of(ficha(main), FichaSide.WHITE))
        assertEquals(TrainStep.Rejected("e4"), t.play(mv("d2d4")))
        // the board did not change: the right move is still accepted afterwards
        assertTrue(t.play(mv("e2e4")) is TrainStep.Accepted)
    }

    @Test fun illegalMoveIsRejectedToo() {
        val t = assertNotNull(LineTrainer.of(ficha(main), FichaSide.WHITE))
        assertTrue(t.play(mv("e2e5")) is TrainStep.Rejected)
    }

    @Test fun lastLineMoveFinishesTheRun() {
        val t = assertNotNull(LineTrainer.of(ficha(main), FichaSide.WHITE))
        t.play(mv("e2e4")); t.play(mv("g1f3"))
        assertEquals(TrainStep.Accepted(null, finished = true), t.play(mv("f1c4")))
        assertTrue(t.finished)
    }

    @Test fun playingBlackTheAppOpens() {
        val t = assertNotNull(LineTrainer.of(ficha(main), FichaSide.BLACK))
        assertEquals("e4", t.appMove())
        assertEquals(TrainStep.Accepted("Nf3", finished = false), t.play(mv("e7e5")))
    }

    @Test fun knownTransposition_otherMoveOrderIsAccepted() {
        // Main line is 1.d4 d5 2.c4 e6; the variation reaches the same position through 1.c4.
        val f = ficha("d4 d5 c4 e6", listOf(FichaLine("Ordem inglesa", "c4 e6 d4 d5", "Mesma posição por outra ordem de lances.")))
        val t = assertNotNull(LineTrainer.of(f, FichaSide.WHITE))
        assertEquals(TrainStep.Accepted("e6", finished = false), t.play(mv("c2c4")))
        assertEquals(TrainStep.Accepted("d5", finished = true), t.play(mv("d2d4")))
    }

    @Test fun positionAfterTheRunIsTheLinesFinalPosition() {
        val t = assertNotNull(LineTrainer.of(ficha(main), FichaSide.WHITE))
        t.play(mv("e2e4")); t.play(mv("g1f3")); t.play(mv("f1c4"))
        val expected = ChessGame.fromFen(ChessGame.STARTING_FEN).also { g ->
            listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4").forEach { assertTrue(g.applyMove(mv(it))) }
        }
        assertEquals(expected.positionKey(), ChessGame.fromFen(t.fen).positionKey())
    }

    @Test fun lineWithIllegalMoveCannotBeTrained() = assertNull(LineTrainer.of(ficha("e4 e5 Qh8"), FichaSide.WHITE))
}
