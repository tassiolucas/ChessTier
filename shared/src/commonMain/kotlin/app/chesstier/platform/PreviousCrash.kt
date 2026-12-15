package app.chesstier.platform

/** Onde o relatório do último crash fica guardado entre duas aberturas (no iOS, um arquivo em Library/Caches). */
interface CrashStore {
    /** Texto gravado pelo crash anterior, ou null se não houver arquivo. Nunca lança. */
    fun read(): String?

    /** Apaga o relatório. Nunca lança. */
    fun clear()
}

/**
 * AC-REL-14: decide se a abertura mostra "O app fechou na última vez". Só existe se o arquivo existir e tiver texto;
 * [dismiss] apaga o arquivo para a tela não voltar na abertura seguinte.
 */
class PreviousCrash(private val store: CrashStore) {
    /** Lido uma vez ao criar: a tela não muda de ideia durante a sessão. */
    val report: String? = store.read()?.takeIf { it.isNotBlank() }

    fun dismiss() = store.clear()
}
