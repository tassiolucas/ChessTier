package app.chesstier.speech

/**
 * Estado de primeiro plano do PROCESSO para a fila de voz (#728): verdadeiro enquanto houver qualquer Activity iniciada.
 *
 * A fila (dentro do facade) vive mais que as Activities e pode haver mais de uma MainActivity no processo (um `am start`/deep link
 * com o app aberto cria outra, `launchMode` standard). O `onStop` da antiga chega depois do `onStart` da nova; se cada Activity
 * escrevesse o próprio estado no facade, a antiga deixaria o app "em segundo plano" com a nova na frente (falas `motor=texto`,
 * motivo "segundo plano"). Por isso o facade só recebe o agregado, e o [attach] (que pode terminar tarde) usa o estado do processo.
 *
 * Chamado só pela thread principal (callbacks de ciclo de vida e `lifecycleScope`).
 */
class ProcessForeground {
    private var started = 0
    private var foreground = false
    private var sink: ((Boolean) -> Unit)? = null

    fun activityStarted() { started++; publish(started > 0) }

    /**
     * [changingConfigurations]: o `onStop` é da recriação (rotação, font_scale); a Activity nova já vem aí, então não corta a
     * fala. HOME/outra tela chegam com `false` e cortam.
     */
    fun activityStopped(changingConfigurations: Boolean) {
        if (started > 0) started--
        if (!changingConfigurations) publish(started > 0)
    }

    /** O facade ficou pronto (talvez bem depois do `onStart`): repassa o estado atual do processo, não o de uma Activity. */
    fun attach(target: (Boolean) -> Unit) {
        sink = target
        target(foreground)
    }

    private fun publish(now: Boolean) {
        if (now == foreground) return
        foreground = now
        sink?.invoke(now)
    }
}

/** Liga o ciclo de vida de UMA Activity ao [ProcessForeground]; cada Activity conta no máximo uma vez. */
class ForegroundSync(private val process: ProcessForeground = ProcessForeground()) {
    private var started = false

    fun onStart() { if (!started) { started = true; process.activityStarted() } }

    fun onStop(changingConfigurations: Boolean = false) {
        if (started) { started = false; process.activityStopped(changingConfigurations) }
    }

    fun attach(target: (Boolean) -> Unit) = process.attach(target)
}
