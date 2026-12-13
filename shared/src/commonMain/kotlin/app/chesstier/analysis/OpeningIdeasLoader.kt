package app.chesstier.analysis

import app.chesstier.platform.logError
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lê e interpreta o `ideas.json` fora da thread de quem chama. [start] volta na hora e é idempotente;
 * até a carga terminar [ideas] é null (a fala sai sem a ideia). Falha de leitura deixa [ideas] null.
 */
class OpeningIdeasLoader(
    private val read: suspend () -> String?,
    private val dispatcher: CoroutineDispatcher,
) {
    @Volatile
    var ideas: OpeningIdeas? = null
        private set

    private val job by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            try {
                ideas = read()?.let(OpeningIdeas::parse)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("Ideias de abertura indisponíveis; a coach só diz o nome", e)
            }
        }
    }

    fun start() { job }
}
