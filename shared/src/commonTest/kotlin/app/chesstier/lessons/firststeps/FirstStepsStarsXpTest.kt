package app.chesstier.lessons.firststeps

import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-TRE-24: estrela pega no desafio de Primeiros passos paga XP; a demonstração e o reinício não pagam. */
class FirstStepsStarsXpTest {
    private val challenge = FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, pieceIndex = 0, run = StarRun.challenge(FirstPiece.ROOK))

    @Test fun `AC-TRE-24 a move that collects one star counts one`() {
        assertEquals(1, FirstStepsFlow.starsCollected(challenge, challenge.tapSquare("f6")))
    }

    @Test fun `AC-TRE-24 a move that passes over two stars counts two`() {
        val onF6 = challenge.tapSquare("f6") // a torre em f6; f2 e a2 ainda faltam
        assertEquals(1, FirstStepsFlow.starsCollected(onF6, onF6.tapSquare("f2")))
        assertEquals(2, FirstStepsFlow.starsCollected(challenge, challenge.copy(run = challenge.run!!.moveTo("f6")!!.moveTo("f2"))))
    }

    @Test fun `AC-TRE-24 a tap that does nothing counts zero`() {
        assertEquals(0, FirstStepsFlow.starsCollected(challenge, challenge.tapSquare("h8")))
    }

    @Test fun `AC-TRE-24 the demonstration stage pays nothing`() {
        val demo = FirstStepsFlow(stage = FirstStepsStage.PIECE, pieceIndex = 0, run = StarRun.demo(FirstPiece.ROOK))
        assertEquals(0, FirstStepsFlow.starsCollected(demo, demo.tapSquare("a4")))
    }

    @Test fun `AC-TRE-24 restarting the challenge gives the stars back and pays nothing`() {
        val moved = challenge.tapSquare("f6")
        assertEquals(0, FirstStepsFlow.starsCollected(moved, moved.restartChallenge()))
    }
}
