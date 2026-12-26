package app.chesstier.analysis

import java.util.concurrent.TimeUnit

/**
 * Garante a morte de [process] sem bloquear sem limite (#1020). `destroy()` manda só SIGTERM, que um processo congelado
 * (SIGSTOP) ou que o ignora deixa pendente, e o pid antigo seguiria vivo com a memória da rede. Por isso:
 *
 * 1. `destroy()` numa thread própria (daemon): no Android ele também fecha stdin/stdout/stderr, e fechar o stdin pode tentar
 *    um flush que bloqueia num pipe cheio de processo congelado. A espera pelo fim do processo é limitada por [graceMs].
 * 2. Se ainda vivo: morte forçada. Na JVM do desktop `destroyForcibly()` é SIGKILL. **No Android não é** (a implementação
 *    não o sobrescreve: vira `destroy()`), então a plataforma passa [hardKill], que manda SIGKILL ao pid; sem [hardKill]
 *    usa-se `destroyForcibly()`. O SIGKILL também solta a thread do passo 1 (o pipe quebra).
 * 3. Espera de até [killWaitMs] pela morte.
 *
 * Nunca escreve no processo (`quit`, flush). [hardKill] só roda com o processo ainda vivo (não recolhido, então o pid não foi
 * reaproveitado), pid > 0 e diferente de [ownPid]; pid ilegível vai para [log] e nada é morto às cegas.
 * Devolve true se o processo morreu dentro dos limites.
 */
internal fun killProcess(
    process: Process,
    graceMs: Long = 300,
    killWaitMs: Long = 2_000,
    hardKill: ((pid: Int) -> Unit)? = null,
    ownPid: Int = 0,
    log: (String) -> Unit = {},
): Boolean {
    Thread({ runCatching { process.destroy() } }, "process-destroy").apply { isDaemon = true; start() }
    if (process.waitFor(graceMs, TimeUnit.MILLISECONDS)) return true
    if (hardKill == null) {
        process.destroyForcibly()
    } else {
        val pid = pidOf(process)
        when {
            pid == null -> log("não consegui ler o pid de '$process': SIGKILL não enviado")
            pid <= 0 || pid == ownPid -> log("pid $pid recusado: SIGKILL não enviado")
            !process.isAlive -> Unit // morreu entre as duas checagens
            else -> hardKill(pid)
        }
    }
    return process.waitFor(killWaitMs, TimeUnit.MILLISECONDS)
}

private val PID_IN_TO_STRING = Regex("""^Process\[pid=(\d+)[,\]]""")

/**
 * Pid lido do `toString()` do processo ("Process[pid=N, hasExited=false]" no Android; "Process[pid=N, exitValue=...]" na JVM),
 * sem reflexão em campo oculto. null se o formato for outro ou o processo já constar como terminado.
 */
internal fun pidOf(process: Process): Int? = pidFromToString(process.toString())

internal fun pidFromToString(text: String): Int? {
    if (text.contains("hasExited=true")) return null
    return PID_IN_TO_STRING.find(text)?.groupValues?.get(1)?.toIntOrNull()
}
