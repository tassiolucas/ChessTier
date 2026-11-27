package app.chesstier.speech

/**
 * Cobertura de voz de uma sessão (partida ou lição, #650): de cada balão apresentado, quantos tiveram áudio do catálogo.
 * Só a corrotina do [SpeechQueue] mexe aqui. Cada balão e o resumo da sessão vão para o log `ChessTier/Voice` via [log].
 */
class VoiceCoverage(private val log: (String) -> Unit = {}) {
    private class Tally { var withAudio = 0; var total = 0; val missed = mutableListOf<String>() }

    private val byOwner = linkedMapOf<String, Tally>()

    /** Um balão de [owner] foi apresentado; [label] identifica a fala (ids do catálogo ou o início do texto). */
    fun record(owner: String?, label: String, withAudio: Boolean) {
        val who = owner ?: UNKNOWN_OWNER
        val tally = byOwner.getOrPut(who) { Tally() }
        tally.total++
        if (withAudio) tally.withAudio++ else if (tally.missed.size < MAX_MISSED) tally.missed += label
        log("balão $who ${if (withAudio) "com áudio" else "sem áudio"} [$label] ${tally.withAudio}/${tally.total}")
    }

    /** Um balão foi trocado por outro antes de aparecer (esperava o áudio): só vai para o log, não conta. */
    fun skipped(owner: String?, label: String) {
        log("balão ${owner ?: UNKNOWN_OWNER} trocado antes de aparecer [$label]")
    }

    /** Linha de resumo da sessão; vazia se nenhum balão foi apresentado. */
    fun summary(): String = byOwner.entries.joinToString("; ") { (who, t) ->
        val pct = if (t.total == 0) 0 else t.withAudio * PERCENT / t.total
        val missed = if (t.missed.isEmpty()) "" else ", sem áudio: ${t.missed.joinToString(" | ")}"
        "$who ${t.withAudio}/${t.total} balões com áudio ($pct%)$missed"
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
