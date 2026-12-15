package app.chesstier.platform

private const val MAX_REPORT_CHARS = 8_000
private const val MAX_CAUSES = 5

/**
 * Texto de um crash para o log e para o arquivo `crash-last.txt` (AC-REL-14). Puro: o iOS só entrega a exceção
 * e a origem (hook do Kotlin/Native, NSException, coroutine); quem lê (log do aparelho, Files) vê a mesma coisa.
 * As primeiras linhas resumem a cadeia de causas (a pilha completa pode ser cortada); nunca lança durante o crash.
 */
fun formatCrashReport(origin: String, error: Throwable): String {
    val out = StringBuilder("CRASH [$origin]")
    val seen = mutableListOf<Throwable>()
    var current: Throwable? = error
    while (current != null && seen.size < MAX_CAUSES && seen.none { it === current }) {
        out.append(if (seen.isEmpty()) " " else "\nCaused by: ").append(describe(current))
        seen += current
        current = current.cause
    }
    out.append("\n").append(runCatching { error.stackTraceToString() }.getOrDefault(""))
    val text = out.toString()
    return if (text.length > MAX_REPORT_CHARS) text.substring(0, MAX_REPORT_CHARS) + "\n[cortado]" else text
}

private fun describe(t: Throwable) = "${t::class.simpleName ?: "Throwable"}: ${t.message ?: "(sem mensagem)"}".take(500)
