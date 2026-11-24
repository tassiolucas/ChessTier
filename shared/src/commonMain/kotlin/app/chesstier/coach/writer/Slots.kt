package app.chesstier.coach.writer

import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.explain.MoveRef
import app.chesstier.insight.Concept
import app.chesstier.insight.PieceType

/**
 * Os espaços que uma frase pode ter. Escrevem-se entre chaves:
 *
 * - `{nome}`: nome do jogador.
 * - `{peca}` "bispo", `{peca_art}` "o bispo", `{seu_peca}` "seu bispo", `{meu_peca}` "meu bispo".
 *   Com `2` ou `3` no fim da palavra-base (`{peca2_art}`, `{seu_peca3}`) vêm a 2ª e a 3ª peça do conceito.
 * - `{alvos}` "a torre e a dama", `{seus_alvos}`, `{meus_alvos}`: as peças atacadas (garfo, cravada, espeto…).
 * - `{casa}`, `{casa2}`: casas do conceito (a do lance, se o conceito não trouxer).
 * - `{lance}` "o lance do cavalo para e5", `{no_lance}` "no lance do cavalo para e5", `{melhor}` "cavalo para c3" (sem artigo)
 *   e `{numero}` "no seu décimo segundo lance": o lance falado por peça e casa (ver [SpokenMove]), nunca em SAN.
 * - `{abertura}`, `{lado}` (roque curto/longo), `{coluna}` ("coluna e").
 * - `{g:feminino|masculino}`: concordância com o gênero da coach ("Obrigad{g:a|o}").
 *
 * Qual peça ocupa cada posição depende do conceito:
 * captura de peça solta e peça solta: 1ª = a peça solta (na captura, a 2ª é quem capturou);
 * garfo: 1ª = quem ataca, 2ª e 3ª = alvos; cravada e espeto: 1ª = quem crava, 2ª = a da frente, 3ª = a de trás;
 * ataque descoberto: 1ª = quem foi liberada, 2ª = o alvo; troca: 1ª = quem captura, 2ª = a capturada;
 * demais: 1ª = a peça do conceito ou, sem conceito, a que se moveu.
 */
internal object SlotSyntax {
    /** Grupos: 1 e 2 = feminino|masculino de `{g:…}`; 3 = nome do espaço. */
    val TOKEN = Regex("""\{(?:g:([^{}|]*)\|([^{}]*)|([a-z_0-9]+))\}""")
    private val PIECE = Regex("""^(seu_|meu_)?peca([23])?(_art)?$""")
    private val FIXED = setOf(
        "nome", "alvos", "seus_alvos", "meus_alvos", "casa", "casa2", "abertura", "lado", "coluna", "titulo",
        "lance", "no_lance", "melhor", "numero", "conceito", "motivo",
        "reply", "reply_casa", "target", "target_casa", "best", "best_casa", "reason", "why",
    )

    fun isKnown(name: String): Boolean = name in FIXED || PIECE.matches(name)

    /** Estimativa de palavras que o espaço ocupa, para o limite de tamanho. */
    fun words(name: String): Int = when {
        name == "nome" || name == "casa" || name == "casa2" || name == "lado" -> 1
        name == "alvos" || name == "seus_alvos" || name == "meus_alvos" -> 5
        name == "abertura" || name == "coluna" -> 2
        name == "titulo" -> 4
        name == "lance" || name == "no_lance" -> 7
        name == "melhor" -> 5
        name == "numero" -> 6
        name == "conceito" || name == "motivo" -> 2
        name == "reply" || name == "target" || name == "best" -> 2
        name == "reply_casa" || name == "target_casa" || name == "best_casa" -> 1
        name == "reason" -> 5
        name == "why" -> 12
        else -> if (name.endsWith("_art") || name.startsWith("seu_") || name.startsWith("meu_")) 2 else 1
    }

    fun slotsIn(text: String): List<String> = TOKEN.findAll(text).mapNotNull { it.groups[3]?.value }.toList()
}

private val TITLE_INTENTS = setOf(
    app.chesstier.coach.director.Intent.INTRODUCE_KNOWLEDGE,
    app.chesstier.coach.director.Intent.KNOWLEDGE_MASTERED,
    app.chesstier.coach.director.Intent.TIER_UP,
)

internal class SlotValues(private val spec: UtteranceSpec, private val ctx: WriterContext) {
    private val hit get() = spec.focus
    private val insight get() = spec.insight
    private val squares get() = hit?.squares.orEmpty()

    /** [1ª, 2ª, 3ª] peças e os alvos, conforme o conceito. */
    private val pieces: Pair<List<PieceType?>, List<PieceType>> by lazy {
        val ps = hit?.pieces.orEmpty()
        val mover = insight?.piece
        when (hit?.concept) {
            Concept.CAPTURES_HANGING -> listOf(ps.getOrNull(0), mover, null) to emptyList()
            Concept.FORK -> listOf(ps.getOrNull(0), ps.getOrNull(1), ps.getOrNull(2)) to ps.drop(1)
            Concept.PIN, Concept.SKEWER -> listOf(ps.getOrNull(0), ps.getOrNull(1), ps.getOrNull(2)) to ps.drop(1)
            Concept.DISCOVERED_ATTACK -> listOf(ps.getOrNull(0), ps.getOrNull(1), null) to ps.drop(1)
            Concept.TRADES_WHEN_AHEAD -> listOf(ps.getOrNull(0), ps.getOrNull(1), null) to emptyList()
            null -> listOf(mover, null, null) to emptyList()
            else -> listOf(ps.firstOrNull() ?: mover, ps.getOrNull(1), null) to emptyList()
        }
    }

    fun value(name: String): String? = when (name) {
        "nome" -> ctx.addressName
        "alvos" -> pieces.second.takeIf { it.isNotEmpty() }?.let { Pecas.lista(it) }
        "seus_alvos" -> pieces.second.takeIf { it.isNotEmpty() }?.let { Pecas.lista(it, Pecas.Forma.SEU) }
        "meus_alvos" -> pieces.second.takeIf { it.isNotEmpty() }?.let { Pecas.lista(it, Pecas.Forma.MEU) }
        "casa" -> when (hit?.concept) {
            Concept.MISSED_HANGING -> squares.lastOrNull()
            else -> squares.firstOrNull()
        } ?: insight?.to
        "casa2" -> when (hit?.concept) {
            Concept.MISSED_HANGING -> squares.firstOrNull()
            else -> squares.getOrNull(1)
        }
        "abertura" -> hit?.detail?.takeIf { hit?.concept == Concept.BOOK_OPENING }
        "lado" -> hit?.detail?.takeIf { hit?.concept == Concept.CASTLES }
        "coluna" -> hit?.detail?.takeIf { hit?.concept in setOf(Concept.ROOK_OPEN_FILE, Concept.SEMI_OPEN_FILE) }
        // Nome do conhecimento ou do tier (#11), vindo do detalhe da fala.
        "titulo" -> spec.detail?.takeIf { spec.intent in TITLE_INTENTS }
        // Fatos da revisão pós-partida (#48).
        "lance", "no_lance", "melhor", "numero", "conceito", "motivo" -> spec.facts[name]
        // O porquê do lance (#61): quem responde é a coach ("meu bispo"), o alvo é do jogador ("seu peão").
        "reply" -> reply()?.let { Pecas.meu(it.piece) }
        "reply_casa" -> reply()?.to
        "target" -> (spec.why as? MoveExplanation.AllowsReply)?.captured?.let { Pecas.seu(it) }
        "target_casa" -> reply()?.to?.takeIf { (spec.why as? MoveExplanation.AllowsReply)?.captured != null }
        "best" -> best()?.let { Pecas.artigo(it.piece) }
        "best_casa" -> best()?.to
        "reason" -> (spec.why as? MoveExplanation.BetterWas)?.let { BetterReasons.text(it.reason) }
        // As razões de um lance bom ou do adversário (#83): até duas, "defende o peão em e4 e controla d5".
        "why" -> SpokenReasons.join(listOfNotNull(spec.why, spec.extraWhy))
        else -> piece(name)
    }

    private fun reply(): MoveRef? = (spec.why as? MoveExplanation.AllowsReply)?.reply

    private fun best(): MoveRef? = (spec.why as? MoveExplanation.BetterWas)?.best

    private fun piece(name: String): String? {
        val m = Regex("""^(seu_|meu_)?peca([23])?(_art)?$""").matchEntire(name) ?: return null
        val index = (m.groupValues[2].ifEmpty { "1" }).toInt() - 1
        val p = pieces.first.getOrNull(index) ?: return null
        return when {
            m.groupValues[1] == "seu_" -> Pecas.seu(p)
            m.groupValues[1] == "meu_" -> Pecas.meu(p)
            m.groupValues[3].isNotEmpty() -> Pecas.artigo(p)
            else -> Pecas.nome(p)
        }
    }
}
