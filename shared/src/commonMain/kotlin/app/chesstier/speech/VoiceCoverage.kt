package app.chesstier.speech

/**
 * Cobertura de voz de uma sessão (partida ou lição, #650): de cada balão apresentado, quantos tiveram áudio do catálogo.
 * Só a corrotina do [SpeechQueue] mexe aqui. Cada balão e o resumo da sessão vão para o log `ChessTier/Voice` via [log].
 */
class VoiceCoverage(private val log: (String) -> Unit = {}) {
    private class Tally {
        var withAudio = 0
        var cut = 0
        var dropped = 0
        var total = 0
        val missed = mutableListOf<String>()
        val cutLabels = mutableListOf<String>()
    }

    private val byOwner = linkedMapOf<String, Tally>()

    /** Um balão de [owner] foi apresentado; [label] identifica a fala (ids do catálogo ou o início do texto). */
    fun record(owner: String?, label: String, withAudio: Boolean) {
        val who = owner ?: UNKNOWN_OWNER
        val tally = byOwner.getOrPut(who) { Tally() }
        tally.total++
        if (withAudio) tally.withAudio++ else if (tally.missed.size < MAX_MISSED) tally.missed += label
        log("balão $who ${if (withAudio) "com áudio" else "sem áudio"} [$label] ${tally.withAudio}/${tally.total}")
    }

    /**
     * O áudio de um balão começou e foi cortado antes do fim (balão novo, ação da pessoa, mudo): entra no total como "cortada",
     * separada de "com áudio" (que só vale para o áudio que tocou até o fim, #674). [cause] diz quem cortou (ação da pessoa, saída de tela,
     * mudo, segundo plano, balão novo): o gate separa "cortada com ação" de "cortada sem ação" (AC-VOZ-05) por esse texto.
     */
    fun cut(owner: String?, label: String, cause: String = "") {
        val who = owner ?: UNKNOWN_OWNER
        val tally = byOwner.getOrPut(who) { Tally() }
        tally.total++
        tally.cut++
        if (tally.cutLabels.size < MAX_MISSED) tally.cutLabels += label
        log("balão $who cortada [$label] ${tally.withAudio}/${tally.total} (cortadas ${tally.cut})${if (cause.isEmpty()) "" else " por: $cause"}")
    }

    /** Um balão foi trocado por outro, ou descartado da fila, antes de aparecer: vai para o log e para a contagem de descartadas, fora do total. */
    fun skipped(owner: String?, label: String) {
        val who = owner ?: UNKNOWN_OWNER
        byOwner.getOrPut(who) { Tally() }.dropped++
        log("balão $who trocado antes de aparecer [$label]")
    }

    /** Linha de resumo da sessão; vazia se nenhum balão foi apresentado. */
    fun summary(): String = byOwner.entries.joinToString("; ") { (who, t) ->
        val pct = if (t.total == 0) 0 else t.withAudio * PERCENT / t.total
        val missed = if (t.missed.isEmpty()) "" else ", sem áudio: ${t.missed.joinToString(" | ")}"
        val cut = if (t.cut == 0) "" else ", ${t.cut} cortadas: ${t.cutLabels.joinToString(" | ")}"
        val dropped = if (t.dropped == 0) "" else ", ${t.dropped} descartadas da fila"
        "$who ${t.withAudio}/${t.total} balões com áudio ($pct%)$missed$cut$dropped"
    }

    /** Fecha a sessão [session]: loga o resumo (se houve balões) e zera a contagem. */
    fun endSession(session: String) {
        if (byOwner.isEmpty()) return
        log("cobertura da sessão ($session): ${summary()}")
        byOwner.clear()
    }

    private companion object {
        const val UNKNOWN_OWNER = "coach"
        const val MAX_MISSED = 6
        const val PERCENT = 100
    }
}
