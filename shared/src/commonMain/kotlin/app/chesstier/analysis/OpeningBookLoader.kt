package app.chesstier.analysis

import app.chesstier.platform.logError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Carrega o livro de aberturas (leitura, parse e índice, ~3 s a frio) fora da thread de quem chama.
 * [start] volta na hora e é idempotente; até a carga terminar, o [OpeningBook] segue com o livro embutido
 * (a fala sai sem o nome da abertura e o nome entra nas falas seguintes). Falha de leitura mantém o embutido.
 */
class OpeningBookLoader(
    private val read: suspend () -> String?,
    private val dispatcher: CoroutineDispatcher,
    private val install: (OpeningIndex) -> Unit = OpeningBook::install,
) {
    private val job by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            try {
                val tsv = read() ?: return@launch
                install(OpeningIndex(OpeningCatalog.parse(tsv)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("Livro de aberturas indisponível; mantendo o embutido", e)
            }
        }
    }

    fun start() { job }

    /** Espera a carga acabar (inicia se preciso): depois disso o livro não muda mais por conta do carregador. */
    suspend fun join() { job.join() }
}
