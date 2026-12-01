package app.chesstier.speech

/**
 * Liga o ciclo de vida de UMA Activity ao estado "primeiro plano" da fila de voz (#728).
 *
 * A fila (dentro do facade) vive mais que a Activity; ao recriar a Activity (mudança de font_scale, por exemplo) o `onStop` da
 * velha marca segundo plano e o `onStart` da nova chega com o facade ainda nulo (ele é publicado depois, fora da main). Sem
 * reaplicar o estado ao publicar, a fila ficava em "segundo plano" com o app na frente e as falas saíam `motor=texto`.
 * Por isso [attach] aplica de imediato o estado atual desta Activity.
 */
class ForegroundSync {
    private var started = false
    private var sink: ((Boolean) -> Unit)? = null

    fun onStart() { started = true; sink?.invoke(true) }

    fun onStop() { started = false; sink?.invoke(false) }

    /** O facade ficou pronto: repassa o estado real desta Activity (o `onStart` pode ter vindo antes). */
    fun attach(target: (Boolean) -> Unit) {
        sink = target
        target(started)
    }
}
