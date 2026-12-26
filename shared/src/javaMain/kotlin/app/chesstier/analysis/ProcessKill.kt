package app.chesstier.analysis

import java.util.concurrent.TimeUnit

/**
 * Garante a morte de [process] sem bloquear sem limite (#1020): `destroy()` manda só SIGTERM, que um processo congelado
 * (SIGSTOP) ou que o ignora deixa pendente, e o pid antigo seguiria vivo com a memória da rede. Por isso: SIGTERM,
 * espera curta ([graceMs]) e, se ainda vivo, SIGKILL ([Process.destroyForcibly]) com espera limitada por [killWaitMs].
 * Não escreve no processo (`quit`, flush) nem fecha seus fluxos: com o pipe cheio de um processo congelado isso trava.
 * Devolve true se o processo morreu dentro dos limites.
 */
internal fun killProcess(process: Process, graceMs: Long = 300, killWaitMs: Long = 2_000): Boolean {
    process.destroy()
    if (process.waitFor(graceMs, TimeUnit.MILLISECONDS)) return true
    process.destroyForcibly()
    return process.waitFor(killWaitMs, TimeUnit.MILLISECONDS)
}
