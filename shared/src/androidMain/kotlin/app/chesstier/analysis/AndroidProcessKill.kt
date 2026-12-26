package app.chesstier.analysis

import app.chesstier.platform.logInfo

/**
 * Mata um processo filho (Stockfish do analista, e o motor do adversário) com morte garantida e limitada, mesmo congelado.
 * No Android `destroyForcibly()` não manda SIGKILL, então o SIGKILL vem de [android.os.Process.killProcess] com o pid do filho.
 * Devolve true se o processo morreu dentro dos limites; a morte em si só se prova no aparelho.
 */
internal fun killAndroidProcess(process: Process, log: (String) -> Unit = { logInfo(it, "ChessTier/Engine") }): Boolean =
    killProcess(
        process,
        hardKill = { pid -> android.os.Process.killProcess(pid) },
        ownPid = android.os.Process.myPid(),
        log = log,
    )
