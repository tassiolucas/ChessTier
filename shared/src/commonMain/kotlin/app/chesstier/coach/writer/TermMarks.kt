package app.chesstier.coach.writer

/**
 * Termos-chave nas falas vêm marcados como `[[centro]]` (a UI os sublinha e abre o glossário, #10).
 * Onde a marcação ainda não é usada (feed, voz), tire-a com [stripTermMarks].
 */
fun stripTermMarks(text: String): String = text.replace("[[", "").replace("]]", "")

/** Termos marcados na fala, na ordem em que aparecem. */
fun termMarks(text: String): List<String> = Regex("""\[\[(.+?)]]""").findAll(text).map { it.groupValues[1] }.toList()

/** Um termo marcado: ocupa [start, end) no texto sem marcas ([ParsedSpeech.plain]). */
data class TermSpan(val term: String, val start: Int, val end: Int)

/** Fala sem as marcas `[[ ]]` e a posição de cada termo marcado nesse texto limpo. */
data class ParsedSpeech(val plain: String, val spans: List<TermSpan>)

private val termMarkRegex = Regex("""\[\[([^\[\]]+)]]""")

/**
 * Lê as marcas `[[termo]]`: o texto resultante é igual a [stripTermMarks] e cada termo
 * traz seu intervalo. Colchetes soltos (sem par) somem do texto, sem virar termo.
 */
fun parseTermMarks(text: String): ParsedSpeech {
    val plain = StringBuilder()
    val spans = mutableListOf<TermSpan>()
    var cursor = 0
    for (match in termMarkRegex.findAll(text)) {
        plain.append(stripTermMarks(text.substring(cursor, match.range.first)))
        val term = match.groupValues[1]
        spans += TermSpan(term, plain.length, plain.length + term.length)
        plain.append(term)
        cursor = match.range.last + 1
    }
    plain.append(stripTermMarks(text.substring(cursor)))
    return ParsedSpeech(plain.toString(), spans)
}
