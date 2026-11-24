package app.chesstier.coach.director

import app.chesstier.coach.CoachPersona
import app.chesstier.coach.writer.Pecas
import app.chesstier.data.LEGACY_DEFAULT_NAME
import app.chesstier.insight.Concept
import app.chesstier.insight.PieceType

/** O que o redator sabe além da [UtteranceSpec]. */
data class WriterContext(
    /** Nome cadastrado no perfil; vazio (ou o "Jogador" antigo) = sem nome. */
    val playerName: String,
    val coach: CoachPersona,
    /** Últimas falas (a mais recente primeiro), para não repetir. */
    val recent: List<String> = emptyList(),
) {
    /** O nome para o vocativo, ou null quando não há nome cadastrado: nesse caso nenhuma fala chama ninguém pelo nome. */
    val addressName: String? = playerName.trim().takeUnless { it.isEmpty() || it.equals(LEGACY_DEFAULT_NAME, ignoreCase = true) }
}

/** Transforma a intenção em texto. Implementações: templates offline (#6), LLM (#16). */
fun interface CoachWriter {
    suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String?
}

/**
 * Redator mínimo e neutro, só para o fluxo funcionar até o banco de frases (#6).
 * Uma frase por intenção, com o conceito em foco.
 */
class BasicCoachWriter : CoachWriter {
    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? {
        val i = spec.insight
        val concept = spec.focus?.concept
        val name = if (spec.addressByName) ctx.addressName?.let { "$it, " }.orEmpty() else ""
        val text = when (spec.intent) {
            Intent.START -> "Vamos lá. Eu comento cada lance e a ideia da posição."
            Intent.RESUME -> "Vamos continuar de onde paramos."
            Intent.TAKEBACK -> "Sem problemas. Pense de novo com calma."
            Intent.GAME_OVER -> when (spec.detail?.substringBefore(':')) {
                "vitoria" -> "Bela vitória."
                "derrota" -> "Dessa vez foi minha. Vamos rever os lances-chave."
                "empate" -> "Empate. Partida equilibrada."
                else -> "Fim de partida."
            }
            Intent.PRAISE -> if (concept != null) "Boa: ${concept.term}." else "Bom lance."
            Intent.EXPLAIN_CONCEPT -> concept?.let { "${i?.let { m -> "${Pecas.nome(m.piece)} para ${m.to}: " }.orEmpty()}${it.displayName.lowercase()}." }
            Intent.NAME_OPENING -> spec.focus?.detail?.let { "Isso é a $it." }
            Intent.WARN -> if (concept == Concept.HANGS_PIECE) {
                "Cuidado: ${pieceName(spec.focus?.pieces?.firstOrNull())} em ${spec.focus?.squares?.firstOrNull()} ficou sem defesa."
            } else {
                "Esse lance perde força."
            }
            Intent.MISSED -> "Havia uma ${concept?.term ?: "oportunidade"} para aproveitar${spec.focus?.squares?.lastOrNull()?.let { " em $it" } ?: ""}."
            Intent.TEACH -> "Posso te mostrar uma coisa? Esse lance tem uma resposta forte."
            Intent.EXPLAIN_WHY -> app.chesstier.coach.writer.SpokenReasons.join(listOfNotNull(spec.why, spec.extraWhy))
                ?.let { "Esse lance $it." } ?: "Esse lance dá ao adversário uma resposta forte."
            Intent.PHASE_TIP -> when (spec.detail) {
                "OPENING" -> "Abertura: peças menores primeiro, depois o roque."
                "ENDGAME" -> "Final: ative o rei e empurre o peão passado."
                else -> "Meio-jogo: ache o plano antes de mexer."
            }
            Intent.PLAIN_COMMENT -> when (spec.detail) {
                "CAPTURE" -> "Captura feita. Confira se não deixou nada solto."
                "CHECK" -> "Xeque! Veja o que ele tem como resposta."
                "CASTLE" -> "Roque feito. Rei mais seguro."
                else -> "Lance anotado."
            }
            Intent.BANTER -> "Hmm, deixa eu pensar nessa."
            Intent.OPPONENT_INTENT -> concept?.let { "Meu lance: ${it.displayName.lowercase()}." }
            Intent.OPPONENT_THREAT -> concept?.let { "Atenção: ${it.term}." }
            Intent.OPPONENT_SLIP -> "Opa, esse lance meu não foi dos melhores."
            Intent.RECURRING_MISTAKE -> "De novo: ${concept?.displayName?.lowercase() ?: "o mesmo erro"}. Vamos prestar atenção nisso."
            Intent.IMPROVEMENT -> "${spec.detail ?: "Algumas"} partidas seguidas sem esse erro: ${concept?.displayName?.lowercase()}. Evolução!"
            Intent.SESSION_FOCUS -> "Hoje o foco é: ${concept?.displayName?.lowercase() ?: "jogar com calma"}."
            Intent.INTRODUCE_KNOWLEDGE -> "Assunto novo para hoje: ${spec.detail ?: concept?.displayName?.lowercase()}."
            Intent.KNOWLEDGE_MASTERED -> "Conhecimento dominado: ${spec.detail ?: concept?.displayName?.lowercase()}!"
            Intent.TIER_UP -> "Você subiu de nível: agora é ${spec.detail}!"
            Intent.REVIEW_RESULT -> "Partida encerrada."
            Intent.REVIEW_BEST -> "Seu melhor momento foi ${spec.facts["lance"] ?: "um dos lances-chave"}."
            Intent.REVIEW_TURNING -> "A partida mudou ${spec.facts["no_lance"] ?: "em um dos lances-chave"}."
            Intent.REVIEW_FOCUS -> "Para a próxima, foco em ${spec.facts["conceito"] ?: "jogar com calma"}."
            Intent.REVIEW_MOMENT -> "Olhe ${spec.facts["lance"] ?: "o lance seguinte"}."
            Intent.HANGING -> "Atenção: ${pieceName(spec.focus?.pieces?.firstOrNull())} está sem defesa e sob ataque."
            Intent.OPINION -> "Lance anotado."
            Intent.CORRECT_FIRST -> "Uma dica: traga mais peças para o jogo."
            Intent.CORRECT_AGAIN -> "Só lembrando: ainda há peças esperando para entrar."
            Intent.CORRECT_ACK -> "Gostei do ajuste."
            Intent.ALERT_MATE, Intent.ALERT_THREAT -> i?.read?.threat?.let(CoachLines::threatAlert) ?: "Cuidado! Tenho uma ameaça contra você."
            Intent.HINT_TACTIC -> if (spec.detail?.startsWith("mate") == true) "Tem um mate à vista para você." else "Tem uma tática boa na posição. Procure."
            Intent.LESSON_TACTIC -> concept?.let { "Essa foi minha: ${it.term}." }
            Intent.PASSED_PAWN -> if (spec.detail == "promote") "Coroação!" else "Seu peão passado está chegando perto."
            Intent.CASTLE_NOTE -> if (spec.detail == "tutor") "Rocei: rei mais seguro." else "Roque feito. Rei mais seguro."
            Intent.EXCHANGE -> if (spec.detail == "queen") "Trocamos as damas." else "Trocamos peças."
            Intent.OUT_OF_BOOK -> "Saímos da teoria. Agora vale o que você entende da posição."
            Intent.PHASE_CHANGE -> when (spec.detail) {
                "ENDGAME" -> "Entramos no final."
                else -> "Chegamos ao meio-jogo."
            }
            Intent.GAME_STATE -> when (spec.detail) {
                "better" -> "Sua posição está melhor agora."
                else -> "Sua posição ficou difícil. Resista com calma."
            }
            Intent.TURNAROUND -> if (spec.detail == "good") "A partida virou a seu favor." else "A partida virou contra você."
            Intent.SEESAW -> "A vantagem está trocando de lado."
            Intent.CONVERT -> "Você está com a vantagem: simplifique e converta."
        } ?: return null
        return name + if (name.isNotEmpty()) text.replaceFirstChar { it.lowercase() } else text
    }

    private fun pieceName(p: PieceType?): String = when (p) {
        PieceType.PAWN -> "o peão"
        PieceType.KNIGHT -> "o cavalo"
        PieceType.BISHOP -> "o bispo"
        PieceType.ROOK -> "a torre"
        PieceType.QUEEN -> "a dama"
        PieceType.KING -> "o rei"
        null -> "uma peça"
    }
}
