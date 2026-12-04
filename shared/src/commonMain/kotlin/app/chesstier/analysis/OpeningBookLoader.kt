package app.chesstier.analysis

import app.chesstier.platform.currentTimeMillis
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Carrega o livro de aberturas (leitura do índice pré-processado `openings.idx`, sem jogar nenhuma linha, #789; o tempo vai para o log) fora da thread de quem chama.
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
                val t0 = currentTimeMillis()
                val text = read() ?: return@launch
                val t1 = currentTimeMillis()
                val index = OpeningIndex.parse(text)
                if (index == null) { logError("Índice de aberturas inválido; mantendo o embutido"); return@launch }
                install(index)
                val t2 = currentTimeMillis()
                logInfo("Livro de aberturas carregado: leitura ${t1 - t0} ms, índice ${t2 - t1} ms, total ${t2 - t0} ms", "OpeningBook")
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
