package app.chesstier.analysis

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking

/** Stub (red): reproduz o comportamento atual, a carga síncrona na thread de quem chama. */
class OpeningBookLoader(
    private val read: suspend () -> String?,
    private val dispatcher: CoroutineDispatcher,
    private val install: (OpeningIndex) -> Unit = OpeningBook::install,
) {
    fun start() {
        val tsv = runBlocking { runCatching { read() }.getOrNull() } ?: return
        install(OpeningIndex(OpeningCatalog.parse(tsv)))
    }
}
