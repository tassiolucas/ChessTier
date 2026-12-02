package app.chesstier.coach.writer

import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningNames
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.review.ReviewExplainer
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.Concept

/** Tipo de bordão (spec #561, seção 7.2): o ponto do catálogo `bordoes` de onde a fala puxa. */
enum class FlourishKind(val id: String) { WIN("acerto"), ALERT("alerta"), CALM("calma") }

/**
 * Da [UtteranceSpec] à fala do catálogo: `FAMILIA.chave` do Anexo A da spec. Só dado e decisão, sem texto;
 * o texto vem do [EventCatalog]. Intenção sem mapa devolve vazio e o chamador cai no banco de frases.
 */
internal object CatalogKeys {
    /** As chaves `FAMILIA.chave` candidatas, da mais específica para a mais geral. */
    fun candidates(spec: UtteranceSpec): List<String> {
        val d = spec.detail
        val concept = spec.focus?.concept
        return when (spec.intent) {
            Intent.ALERT_MATE -> listOf("ALERTA.${d ?: "mate1"}")
            Intent.ALERT_THREAT -> listOf("ALERTA.captura")
            Intent.PRAISE -> listOf("TATICA." + (praiseKey[concept] ?: "material"))
            Intent.HINT_TACTIC -> listOfNotNull(d?.takeIf { it.startsWith("mate") }?.let { "DICA.$it" }, "DICA.geral")
            Intent.LESSON_TACTIC -> listOfNotNull(lessonKey[concept]?.let { "ADVERSARIO.$it" })
            Intent.MISSED -> listOf("PERDIDA." + (missedKey[concept] ?: "geral"), "PERDIDA.geral")
            Intent.EXPLAIN_WHY, Intent.TEACH -> errorKeys(spec)
            Intent.WARN -> listOf(if (concept == Concept.HANGS_PIECE) "ERRO.solta" else "ERRO.geral", "ERRO.geral")
            Intent.HANGING -> if (d == "lost") listOf("SOLTA.perdida") else listOf("ERRO.solta", "ERRO.geral")
            Intent.EXPLAIN_CONCEPT -> listOfNotNull(planKey[concept]?.let { "PLANO.$it" })
            Intent.PASSED_PAWN -> listOf(if (d == "promote") "PLANO.coroa" else "PLANO.avanca")
            Intent.CASTLE_NOTE -> listOf(if (d == "tutor") "ROQUE.ele" else "ROQUE.eu")
            Intent.EXCHANGE -> listOf("TROCA." + when (d) { "queen" -> "damas"; "ahead" -> "frente"; "behind" -> "atras"; else -> "igual" })
            Intent.OUT_OF_BOOK -> listOf("ABERTURA.saiu")
            Intent.PHASE_CHANGE -> listOf(if (d == "ENDGAME") "FASE.final" else "FASE.meio")
            Intent.GAME_STATE -> listOf(if (d == "better") "ESTADO.melhor" else "ESTADO.pior")
            Intent.TURNAROUND -> listOf(if (d == "good") "ESTADO.virada_boa" else "ESTADO.virada_ruim")
            Intent.SEESAW -> listOf("ESTADO.gangorra")
            Intent.CONVERT -> listOf("ESTADO.converter")
            Intent.PHASE_TIP -> listOf("DICA_FASE." + when (d) { "OPENING" -> "abertura"; "ENDGAME" -> "final"; else -> "meio" })
            Intent.GAME_OVER -> gameOverKey(d).let { listOf("FIM.$it", "FIM.${it.substringBefore('_')}") }.distinct()
            Intent.REVIEW_SCENE -> listOfNotNull(ReviewExplainer.sceneKeyOf(d)?.let { "REV.cena.$it" })
            Intent.REVIEW_WHY -> listOfNotNull(d?.let { "REV.porque.$it" })
            Intent.REVIEW_LESSON -> listOfNotNull(d?.let { "REV.licao.$it" })
            // Banco antigo, memória e revisão (#651): frase fixa; o que era dinâmico (peça, lance, tema) vai em [detail].
            Intent.OPINION -> listOfNotNull(d?.let { "OPINIAO.$it" }, "OPINIAO.generic_neutral")
            Intent.CORRECT_FIRST -> listOf("CORRIGE.${d ?: "dev"}")
            Intent.CORRECT_AGAIN -> listOf("LEMBRA.${d ?: "dev"}")
            Intent.CORRECT_ACK -> listOf("CORRIGE.ok")
            Intent.TAKEBACK -> listOf("PARTIDA.desfeito")
            Intent.START -> listOf("PARTIDA.inicio")
            Intent.RESUME -> listOf("MAPA.volta")
            Intent.PLAIN_COMMENT -> listOf("COMENTA." + plainKey(d))
            Intent.OPPONENT_INTENT -> listOf("ADVERSARIO.meu_lance")
            Intent.OPPONENT_SLIP -> listOf("ADVERSARIO.escorreguei")
            Intent.RECURRING_MISTAKE -> listOf("MEMORIA.repete")
            Intent.IMPROVEMENT -> listOf("MEMORIA.melhora")
            Intent.SESSION_FOCUS -> listOf("MEMORIA.foco")
            Intent.INTRODUCE_KNOWLEDGE -> listOf("MEMORIA.novo")
            Intent.KNOWLEDGE_MASTERED -> listOf("MEMORIA.dominado")
            Intent.TIER_UP -> listOf("MEMORIA.nivel")
            Intent.REVIEW_RESULT -> listOf("REVISAO." + (d?.substringBefore(':')?.takeIf { it in RESULTS } ?: "fim"))
            Intent.REVIEW_BEST -> listOf("REVISAO.melhor")
            Intent.REVIEW_TURNING -> listOf(if (d == "opponent") "REVISAO.virada_adversario" else "REVISAO.virada_jogador")
            Intent.REVIEW_FOCUS -> listOf("REVISAO.foco")
            Intent.NAME_OPENING -> listOf("ABERTURA.livro") // o nome da família com clipe NOME vem de [openingName]; sem ele, a fala fixa "abertura conhecida" e o nome vai no detalhe
        }
    }

    private val RESULTS = setOf("vitoria", "derrota", "empate")
    private fun plainKey(d: String?) = when (d) { "CAPTURE" -> "captura"; "CHECK" -> "xeque"; "CASTLE" -> "roque"; else -> "anotado" }

    /**
     * A fala da abertura (`NOME.NN`): a família pelo nome em português no texto; senão o clipe longo que a seção `apelidos` aponta; senão a fala
     * curta só com o nome (`NOME.040` em diante, #759) quando o áudio já está no pacote. Null se nenhuma existe, e o redator cai na frase pronta `ABERTURA.livro` com o nome no texto menor.
     */
    fun openingName(spec: UtteranceSpec, catalog: EventCatalog): VoiceClip? {
        if (spec.intent != Intent.NAME_OPENING) return null
        val detail = spec.focus?.detail ?: return null
        val family = detail.substringBefore(',').substringBefore(':').trim().takeIf { it.isNotEmpty() } ?: return null
        val pt = OpeningNames.translate(family)
        val byFamily = familyClip(pt, catalog)
        // "Queen's Pawn Game: Accelerated London System" é Londres, não "Abertura do Peão da Dama": quando a família é só o rótulo genérico
        // do primeiro lance, a variante que o livro completo nomeia é que diz qual abertura é (#766).
        if (OpeningBook.OpeningName(pt, 0).isGeneric) variantClip(detail, catalog)?.let { return it }
        return byFamily
    }

    private fun familyClip(pt: String, catalog: EventCatalog): VoiceClip? =
        catalog.family("NOME").firstOrNull { it.text.contains(pt, ignoreCase = true) } ?: catalog.alias(pt) ?: catalog.shortName(pt)

    /** O clipe da variante ("Sistema Acelerado de Londres" contém "Sistema de Londres"); a variante vem em pt-BR, já traduzida pelo livro. */
    private fun variantClip(detail: String, catalog: EventCatalog): VoiceClip? {
        val variant = OpeningNames.translate(detail).substringAfter(", ", "").substringBefore(',').trim().takeIf { it.isNotEmpty() } ?: return null
        return catalog.nameWithin(variant)
    }

    /** O bordão que combina com o evento (seção 7.2); null = esta fala não leva bordão. Alerta de mate nunca leva (A1 interrompe). */
    fun flourish(spec: UtteranceSpec): FlourishKind? = when (spec.event) {
        CommentaryEvent.T1, CommentaryEvent.P4 -> FlourishKind.WIN
        CommentaryEvent.A2, CommentaryEvent.E1, CommentaryEvent.E2, CommentaryEvent.T3, CommentaryEvent.T4 -> FlourishKind.ALERT
        CommentaryEvent.F2 -> if (spec.detail == "better") FlourishKind.WIN else FlourishKind.CALM
        CommentaryEvent.F3 -> if (spec.detail == "good") FlourishKind.WIN else FlourishKind.CALM
        CommentaryEvent.G1 -> when (spec.detail?.substringBefore(':')) {
            "vitoria" -> FlourishKind.WIN
            "derrota" -> FlourishKind.CALM
            else -> null
        }
        else -> null
    }

    /** O detalhe silencioso: onde e qual peça. Nunca é falado (D1). */
    fun detail(spec: UtteranceSpec): String? {
        factsDetail(spec)?.let { return it }
        val why = spec.why
        if (why is MoveExplanation.AllowsReply) return "${Pecas.nome(why.reply.piece)} ${why.reply.from}→${why.reply.to}"
        if (why is MoveExplanation.BetterWas) return "melhor: ${why.best.from}→${why.best.to}"
        val focus = spec.focus
        val square = focus?.squares?.lastOrNull()
        if (focus != null && square != null) {
            val piece = focus.pieces.firstOrNull() ?: spec.insight?.piece
            return if (piece != null) "${Pecas.nome(piece)} em $square" else "em $square"
        }
        if (spec.intent == Intent.ALERT_THREAT || spec.intent == Intent.ALERT_MATE) {
            spec.insight?.read?.threat?.let { return "ameaça em ${it.target}" }
        }
        return null
    }

    /** Detalhe das falas fixas novas: o tema, o lance ou o nível que a frase não diz (#651). */
    private fun factsDetail(spec: UtteranceSpec): String? = when (spec.intent) {
        Intent.REVIEW_BEST -> spec.facts["lance"]
        Intent.REVIEW_TURNING -> spec.facts["no_lance"]
        Intent.REVIEW_FOCUS -> spec.facts["conceito"]
        Intent.RECURRING_MISTAKE, Intent.SESSION_FOCUS, Intent.OPPONENT_INTENT -> spec.focus?.concept?.displayName
        Intent.IMPROVEMENT -> listOfNotNull(spec.detail?.let { "$it partidas seguidas" }, spec.focus?.concept?.displayName).joinToString(": ").ifEmpty { null }
        Intent.INTRODUCE_KNOWLEDGE, Intent.KNOWLEDGE_MASTERED -> spec.detail ?: spec.focus?.concept?.displayName
        Intent.TIER_UP -> spec.detail
        Intent.NAME_OPENING -> spec.focus?.detail
        else -> null
    }

    private fun errorKeys(spec: UtteranceSpec): List<String> {
        val why = spec.why
        val key = when {
            why is MoveExplanation.AllowsReply -> when (why.key) {
                "REPLY_CHECKMATE" -> "mate"
                "REPLY_CAPTURE" -> "captura"
                else -> "garfo"
            }
            why is MoveExplanation.BetterWas -> "posicional"
            spec.event == CommentaryEvent.E2 -> "leve"
            spec.focus?.concept == Concept.HANGS_PIECE -> "solta"
            else -> "geral"
        }
        return listOf("ERRO.$key", "ERRO.geral").distinct()
    }

    private fun gameOverKey(detail: String?): String {
        val (result, reason) = (detail ?: "").split(':', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val mate = reason.contains("mate", ignoreCase = true)
        return when (result) {
            "vitoria" -> if (mate) "vitoria_mate" else "vitoria"
            "derrota" -> if (mate) "derrota_mate" else "derrota"
            "empate" -> if (reason.contains("stalemate", true) || reason.contains("afog", true)) "afogamento" else "empate"
            else -> "empate"
        }
    }

    private val praiseKey = mapOf(
        Concept.FORK to "garfo", Concept.PIN to "cravada", Concept.SKEWER to "espeto", Concept.DISCOVERED_ATTACK to "descoberto",
        Concept.CAPTURES_HANGING to "solta", Concept.MATE_THREAT to "ameaca", Concept.CHECKMATE to "mate",
    )
    private val lessonKey = mapOf(
        Concept.FORK to "garfo", Concept.PIN to "cravada", Concept.SKEWER to "espeto",
        Concept.DISCOVERED_ATTACK to "descoberto", Concept.MATE_THREAT to "mate",
    )
    private val missedKey = mapOf(
        Concept.MISSED_HANGING to "solta", Concept.CAPTURES_HANGING to "solta", Concept.FORK to "garfo",
        Concept.MATE_THREAT to "mate", Concept.CHECKMATE to "mate",
    )
    private val planKey = mapOf(
        Concept.ROOK_OPEN_FILE to "colunaaberta", Concept.SEMI_OPEN_FILE to "semiaberta", Concept.KNIGHT_OUTPOST to "posto",
        Concept.BISHOP_PAIR_GAINED to "bispos", Concept.ROOK_ON_SEVENTH to "setima", Concept.ISOLATES_ENEMY_PAWN to "isolado",
        Concept.KING_SHIELD_BROKEN to "reiexposto", Concept.HOLE_NEAR_KING to "casafraca", Concept.PASSED_PAWN_CREATED to "passado",
        Concept.PASSED_PAWN_PUSH to "avanca", Concept.KING_ACTIVATION to "reiativo", Concept.OPPOSITION to "oposicao",
        Concept.SQUARE_RULE to "quadrado", Concept.KING_IN_FRONT_OF_PAWN to "reifrente", Concept.ROOK_PAWN_DRAW to "peaotorre",
        Concept.LUCENA_BRIDGE to "lucena", Concept.PHILIDOR_DEFENSE to "philidor",
    )

    /** Toda `FAMILIA.chave` que o mapa pode pedir; o teste confere que o catálogo da Sarah tem cada uma. */
    val allKeys: Set<String> by lazy {
        buildSet {
            addAll(listOf("mate1", "mate2", "mate3", "captura").map { "ALERTA.$it" })
            addAll(praiseKey.values.map { "TATICA.$it" } + "TATICA.material")
            addAll(listOf("mate1", "mate2", "mate3", "geral").map { "DICA.$it" })
            addAll(lessonKey.values.map { "ADVERSARIO.$it" })
            addAll(missedKey.values.map { "PERDIDA.$it" } + "PERDIDA.geral")
            addAll(listOf("mate", "captura", "garfo", "posicional", "leve", "solta", "geral").map { "ERRO.$it" })
            addAll(planKey.values.map { "PLANO.$it" } + listOf("PLANO.coroa", "PLANO.avanca"))
            addAll(listOf("ABERTURA.livro", "ROQUE.eu", "ROQUE.ele", "TROCA.damas", "TROCA.frente", "TROCA.atras", "TROCA.igual", "ABERTURA.saiu"))
            addAll(listOf("FASE.meio", "FASE.final", "ESTADO.melhor", "ESTADO.pior", "ESTADO.virada_boa", "ESTADO.virada_ruim"))
            addAll(listOf("ESTADO.gangorra", "ESTADO.converter", "DICA_FASE.abertura", "DICA_FASE.meio", "DICA_FASE.final"))
            addAll(ReviewExplainer.catalogIds())
            addAll(listOf("vitoria_mate", "vitoria", "derrota_mate", "derrota", "empate", "afogamento").map { "FIM.$it" })
            addAll(listOf("generic_neutral", "dev", "king", "queen", "repeat").map { if (it.startsWith("generic")) "OPINIAO.$it" else "CORRIGE.$it" })
            addAll(listOf("dev", "king", "queen", "repeat").map { "LEMBRA.$it" } + listOf("CORRIGE.ok", "SOLTA.perdida", "PARTIDA.desfeito", "PARTIDA.inicio", "MAPA.volta"))
            addAll(listOf("captura", "xeque", "roque", "anotado").map { "COMENTA.$it" } + listOf("ADVERSARIO.meu_lance", "ADVERSARIO.escorreguei"))
            addAll(listOf("repete", "melhora", "foco", "novo", "dominado", "nivel").map { "MEMORIA.$it" })
            addAll(listOf("vitoria", "derrota", "empate", "fim", "melhor", "virada_jogador", "virada_adversario", "foco", "lance").map { "REVISAO.$it" })
        }
    }
}
