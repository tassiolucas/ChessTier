package app.chesstier.coach.writer

/**
 * Termos-chave nas falas vêm marcados como `[[centro]]` (a UI os sublinha e abre o glossário, #10).
 * Onde a marcação ainda não é usada (feed, voz), tire-a com [stripTermMarks].
 */
fun stripTermMarks(text: String): String = text.replace("[[", "").replace("]]", "")

/** Termos marcados na fala, na ordem em que aparecem. */
fun termMarks(text: String): List<String> = Regex("""\[\[(.+?)]]""").findAll(text).map { it.groupValues[1] }.toList()
