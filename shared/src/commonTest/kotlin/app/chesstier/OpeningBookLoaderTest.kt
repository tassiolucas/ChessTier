package app.chesstier

import app.chesstier.analysis.OpeningBookLoader
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A carga do livro (leitura + parse + índice) não pode rodar no dispatcher de quem chama (a Main). */
@OptIn(ExperimentalCoroutinesApi::class)
class OpeningBookLoaderTest {
    private val tsv = OpeningIndex(OpeningCatalog.parse("# fonte\nC20\tKing's Pawn Game\t1. e4 e5\n")).toPrecomputed()

    /** Dispatcher que só conta quanto trabalho recebeu e o deixa na fila do scheduler de teste. */
    private class CountingDispatcher(private val inner: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatched = 0
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatched++
            inner.dispatch(context, block)
        }
    }

    @Test
    fun startReturnsBeforeLoadingAndLoadsOnTheInjectedDispatcher() = runTest {
        val worker = CountingDispatcher(StandardTestDispatcher(testScheduler))
        var installed: OpeningIndex? = null
        val loader = OpeningBookLoader(
            read = { tsv },
            dispatcher = worker,
            install = { installed = it },
        )

        loader.start()

        assertEquals(null, installed, "start() não pode carregar o livro de forma síncrona")
        advanceUntilIdle()
        assertTrue(worker.dispatched > 0, "a carga tem de ir para o dispatcher injetado")
        assertTrue(installed != null, "o livro entra depois da carga")
    }

    @Test
    fun startTwiceLoadsOnce() = runTest {
        var reads = 0
        val loader = OpeningBookLoader(
            read = { reads++; tsv },
            dispatcher = StandardTestDispatcher(testScheduler),
            install = {},
        )
        loader.start(); loader.start()
        advanceUntilIdle()
        assertEquals(1, reads)
    }

    @Test
    fun readFailureKeepsBuiltInBook() = runTest {
        var installed = false
        val loader = OpeningBookLoader(
            read = { error("sem recurso") },
            dispatcher = StandardTestDispatcher(testScheduler),
            install = { installed = true },
        )
        loader.start()
        advanceUntilIdle()
        assertFalse(installed)
    }
}
