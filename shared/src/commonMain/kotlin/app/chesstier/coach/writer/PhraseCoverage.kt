package app.chesstier.coach.writer

import app.chesstier.coach.director.Intent
import app.chesstier.insight.Concept

/**
 * Chaves (intent, conceito) que o [app.chesstier.coach.director.CommentaryDirector] pode produzir
 * e que, portanto, o banco precisa cobrir com frases específicas.
 *
 * `MISSED_HANGING` nunca aparece em `MoveInsight.concepts` (só em `missed`), por isso só entra
 * nas intenções de "o que faltou". `BOOK_OPENING` só vira NAME_OPENING e `HANGS_PIECE` só
 * vira aviso/ensino (jogador) ou escorregão (coach).
 */
object PhraseCoverage {
    private val tactics = listOf(
        Concept.CAPTURES_HANGING, Concept.FORK, Concept.PIN, Concept.SKEWER,
        Concept.DISCOVERED_ATTACK, Concept.CHECK, Concept.MATE_THREAT, Concept.CHECKMATE,
    )

    /** Conceitos que o diretor explica (EXPLAIN_CONCEPT/OPPONENT_INTENT): todos os que podem estar no lance. */
    private val explainable = Concept.entries.filter {
        it != Concept.BOOK_OPENING && it != Concept.HANGS_PIECE && it != Concept.MISSED_HANGING
    }

    /** Intenções do comentarista (#561, I2): falam pelo redator básico até o catálogo de frases (I4/I5). */
    val catalogIntents: Set<Intent> = setOf(
        Intent.ALERT_MATE, Intent.ALERT_THREAT, Intent.HINT_TACTIC, Intent.LESSON_TACTIC, Intent.PASSED_PAWN, Intent.CASTLE_NOTE,
        Intent.EXCHANGE, Intent.OUT_OF_BOOK, Intent.PHASE_CHANGE, Intent.GAME_STATE, Intent.TURNAROUND, Intent.SEESAW, Intent.CONVERT,
    )

    val required: List<Pair<Intent, String>> = buildList {
        for (c in tactics) add(Intent.PRAISE to c.name)
        for (c in explainable) add(Intent.EXPLAIN_CONCEPT to c.name)
        add(Intent.EXPLAIN_CONCEPT to TemplateWriter.PIN_RECOGNITION_KEY)
        for (c in explainable) add(Intent.OPPONENT_INTENT to c.name)
        add(Intent.OPPONENT_INTENT to TemplateWriter.PIN_RECOGNITION_KEY)
        for (c in tactics) add(Intent.OPPONENT_THREAT to c.name)
        add(Intent.NAME_OPENING to Concept.BOOK_OPENING.name)
        add(Intent.WARN to Concept.HANGS_PIECE.name)
        for (c in listOf(Concept.MISSED_HANGING, Concept.FORK)) add(Intent.MISSED to c.name)
        for (c in listOf(Concept.HANGS_PIECE, Concept.MISSED_HANGING, Concept.FORK)) add(Intent.TEACH to c.name)
        add(Intent.OPPONENT_SLIP to Concept.HANGS_PIECE.name)
        for (k in TemplateWriter.WHY_KEYS) add(Intent.EXPLAIN_WHY to k)
        for (k in TemplateWriter.PHASE_KEYS) add(Intent.PHASE_TIP to k)
        for (k in TemplateWriter.PLAIN_KEYS) add(Intent.PLAIN_COMMENT to k)
        // Intenções gerais (sem conceito).
        for (i in listOf(
            Intent.PRAISE, Intent.EXPLAIN_CONCEPT, Intent.NAME_OPENING, Intent.WARN, Intent.MISSED, Intent.TEACH, Intent.EXPLAIN_WHY,
            Intent.BANTER, Intent.OPPONENT_INTENT, Intent.OPPONENT_THREAT, Intent.OPPONENT_SLIP,
            Intent.START, Intent.RESUME, Intent.TAKEBACK, Intent.PHASE_TIP, Intent.PLAIN_COMMENT,
        )) add(i to PhraseBank.GENERIC)
        for (r in TemplateWriter.GAME_RESULTS) add(Intent.GAME_OVER to r)
        // Revisão pós-partida (#48).
        for (r in TemplateWriter.GAME_RESULTS) add(Intent.REVIEW_RESULT to r)
        for (k in TemplateWriter.REVIEW_MOMENT_KEYS) add(Intent.REVIEW_MOMENT to k)
        for (k in TemplateWriter.REVIEW_TURNING_KEYS) add(Intent.REVIEW_TURNING to k)
        for (i in listOf(Intent.REVIEW_MOMENT, Intent.REVIEW_BEST, Intent.REVIEW_FOCUS)) add(i to PhraseBank.GENERIC)
        // Árvore de conhecimentos (#11): cada conceito que representa um nó.
        for (lead in app.chesstier.knowledge.KnowledgeTree.nodes.mapNotNull { it.lead }.distinct()) {
            add(Intent.INTRODUCE_KNOWLEDGE to lead.name)
            add(Intent.KNOWLEDGE_MASTERED to lead.name)
        }
        add(Intent.INTRODUCE_KNOWLEDGE to PhraseBank.GENERIC)
        add(Intent.KNOWLEDGE_MASTERED to PhraseBank.GENERIC)
        add(Intent.TIER_UP to PhraseBank.GENERIC)
        // Memória entre partidas (#12): erros recorrentes, evolução e foco da sessão.
        for (i in listOf(Intent.RECURRING_MISTAKE, Intent.IMPROVEMENT, Intent.SESSION_FOCUS)) {
            for (c in app.chesstier.memory.NEGATIVE_CONCEPTS) add(i to c.name)
            add(i to PhraseBank.GENERIC)
        }
    }
}

/** Confere a estrutura de um [PhraseBank]. Devolve a lista de problemas (vazia = banco válido). */
object PhraseBankValidator {
    /** Limite de sanidade, só contra fala absurda: não há meta de tamanho, a ideia dita o comprimento. */
    const val SANITY_MAX_WORDS = 45
    const val MIN_VARIATIONS = 3
    /** Variações sem {nome}, para as falas em que o diretor não chama o jogador pelo nome. */
    const val MIN_NAMELESS = 2

    fun validate(bank: PhraseBank, required: List<Pair<Intent, String>> = PhraseCoverage.required): List<String> {
        val problems = mutableListOf<String>()
        val intents = Intent.entries.map { it.name }.toSet()
        val keys = Concept.entries.map { it.name }.toSet() + PhraseBank.GENERIC + TemplateWriter.GAME_RESULTS +
            TemplateWriter.PHASE_KEYS + TemplateWriter.PLAIN_KEYS + TemplateWriter.REVIEW_MOMENT_KEYS + TemplateWriter.REVIEW_TURNING_KEYS +
            TemplateWriter.WHY_KEYS + TemplateWriter.PIN_RECOGNITION_KEY
        val tones = app.chesstier.coach.director.Tone.entries.map { it.name }.toSet() + PhraseBank.GENERIC
        val seen = mutableMapOf<String, String>()

        for (e in bank.entries()) {
            val where = "${e.intent}/${e.key}/${e.tone}: \"${e.phrase.text}\""
            if (e.intent !in intents) problems += "intent desconhecida: ${e.intent}"
            if (e.key !in keys) problems += "chave desconhecida: ${e.intent}/${e.key}"
            if (e.tone !in tones) problems += "tom desconhecido: ${e.intent}/${e.key}/${e.tone}"
            val text = e.phrase.text
            if (text.isBlank()) { problems += "frase vazia em ${e.intent}/${e.key}"; continue }
            for (slot in SlotSyntax.slotsIn(text)) {
                if (!SlotSyntax.isKnown(slot)) problems += "espaço inexistente {$slot} em $where"
            }
            val stripped = SlotSyntax.TOKEN.replace(text) { "" }
            if ('{' in stripped || '}' in stripped) problems += "chaves mal formadas em $where"
            val opens = Regex("""\[\[""").findAll(text).count()
            val closes = Regex("""]]""").findAll(text).count()
            if (opens != closes || stripTermMarks(text).any { it == '[' || it == ']' } || Regex("""\[\[\s*]]""").containsMatchIn(text)) {
                problems += "marcação [[ ]] desbalanceada em $where"
            }
            val words = wordCount(text)
            if (words > SANITY_MAX_WORDS) problems += "$words palavras (máx. $SANITY_MAX_WORDS) em $where"
            if (text.last() !in ".!?") problems += "sem pontuação final em $where"
            if (text.contains("  ")) problems += "espaço duplo em $where"
            val norm = TemplateWriter.normalize(text)
            seen[norm]?.let { problems += "frase repetida no banco: $where (também em $it)" }
            seen[norm] = "${e.intent}/${e.key}"
        }

        for ((intent, key) in required) {
            val all = bank.all(intent, key)
            if (all.size < MIN_VARIATIONS) problems += "$intent/$key tem ${all.size} variações (mín. $MIN_VARIATIONS)"
            val nameless = all.count { "nome" !in SlotSyntax.slotsIn(it.text) }
            if (nameless < MIN_NAMELESS) problems += "$intent/$key tem $nameless variações sem {nome} (mín. $MIN_NAMELESS)"
        }
        return problems
    }

    /** Palavras da frase como o jogador a lê (espaços contam pelo que costumam ocupar). */
    fun wordCount(text: String): Int {
        var total = 0
        var rest = text
        SlotSyntax.TOKEN.findAll(text).forEach { m ->
            total += m.groups[1]?.value?.trim()?.split(' ')?.size ?: m.groups[3]?.value?.let { SlotSyntax.words(it) } ?: 0
            rest = rest.replace(m.value, " ")
        }
        total += stripTermMarks(rest).split(Regex("""\s+""")).count { w -> w.any { it.isLetterOrDigit() } }
        return total
    }
}
