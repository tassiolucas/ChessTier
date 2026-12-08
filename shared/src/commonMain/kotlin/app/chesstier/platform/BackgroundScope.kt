package app.chesstier.platform

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.SupervisorJob

/**
 * Falha numa corrotina de fundo é registrada no log, não vira exceção não tratada do processo (no desktop de teste ela
 * escapava para o coletor do kotlinx-coroutines-test e derrubava o próximo teste com UncaughtExceptionsBeforeTest).
 */
val backgroundFailureLogger: CoroutineExceptionHandler = CoroutineExceptionHandler { _, error ->
    logError("falha numa corrotina de fundo", error)
}

/** Escopo de fundo de longa vida: supervisor + [backgroundFailureLogger]. */
fun backgroundScope(dispatcher: CoroutineDispatcher): CoroutineScope =
    CoroutineScope(SupervisorJob() + dispatcher + backgroundFailureLogger)
