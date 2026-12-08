package app.chesstier

import app.chesstier.board.ChessnutBoard
import app.chesstier.board.SimulatedChessnutBoard
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Sem AC no livro de aceite (fix de flaky: Regressivo rc-20261208a, shard 4, run 48072119600).
 * Uma corrotina de fundo do [TrainingFacade] que falha não pode virar exceção não tratada do processo: ela vazava para o
 * coletor do kotlinx-coroutines-test e derrubava o PRÓXIMO teste do mesmo JVM com UncaughtExceptionsBeforeTest.
 */
class FacadeBackgroundFailureIsolationTest {
    private class ExplodingFlow<T>(private val real: StateFlow<T>) : StateFlow<T> by real {
        override val replayCache: List<T> get() = real.replayCache
        override suspend fun collect(collector: FlowCollector<T>): Nothing = throw IllegalStateException("falha de fundo simulada")
    }

    @Test
    fun aBackgroundFailureInTheFacadeDoesNotBreakTheNextRunTest() {
        // O primeiro runTest instala o coletor de exceções (como no processo real, onde há testes antes).
        runTest { }
        val sim = SimulatedChessnutBoard(connected = false)
        val exploding = object : ChessnutBoard by sim {
            override val connected: StateFlow<Boolean> = ExplodingFlow(sim.connected)
        }
        val facade = TrainingFacade(random = Random(1), board = exploding)
        runBlocking { delay(500) } // a corrotina de fundo do facade falha aqui, fora de qualquer runTest
        var ran = false
        runTest { ran = true } // lançava UncaughtExceptionsBeforeTest
        assertEquals(true, ran)
        runBlocking { facade.shutdown() }
    }
}
