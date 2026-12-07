package app.chesstier.gate

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * AC-REL-09 (gate de regressão estável) e AC-ACA-04 (prints das telas da Academia), #898: no run 47765575893 os 6 prints de
 * tactics-daily e tactics-cycle saíram sem o tabuleiro, porque a espera parava em 200 passos e tirava o print mesmo assim.
 * A carga atrasada é simulada: o "tabuleiro" só aparece depois de K quadros.
 */
class PrintGateAwaitBoardTest {
    @Test
    fun waitsForTheBoardWhenItLoadsLate() {
        var frames = 0
        val used = PrintGate.awaitBoard(maxSteps = 200, step = { frames++ }) { frames >= 150 }
        assertEquals(150, used)
        assertTrue(frames >= 150, "o print teria saído antes do tabuleiro")
    }

    @Test
    fun doesNotStepWhenTheBoardIsAlreadyThere() {
        var frames = 0
        assertEquals(0, PrintGate.awaitBoard(maxSteps = 200, step = { frames++ }) { true })
        assertEquals(0, frames)
    }

    @Test
    fun failsWithAClearMessageWhenTheBoardNeverLoads() {
        var frames = 0
        val e = assertFailsWith<IllegalStateException> { PrintGate.awaitBoard(maxSteps = 200, step = { frames++ }) { false } }
        assertEquals("tabuleiro não carregou em 200 passos", e.message)
        assertEquals(200, frames)
    }
}
