package app.chesstier.coach.reaction

import app.chesstier.analysis.MoveQuality
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.reaction.Expression.*
import app.chesstier.coach.writer.VoiceLine
import app.chesstier.insight.Concept
import app.chesstier.insight.MoveInsight

/**
 * A tabela do #622: acontecimento → [Cue]. Pura; o tempo e a prioridade entre reações são do [ReactionEngine].
 *
 * Duas portas de entrada, sem repetir a decisão do comentarista (#600):
 * - [forMove]: o estado do lance (erro grave, peça de graça, mate, vantagem), valha ele fala ou não;
 * - [forUtterance]: a fala que o diretor escolheu, pelo evento. A expressão do campo `expressao` do catálogo vem antes;
 *   a tag de voz ([fromTag]) cobre o que o evento não decide.
 */
object ReactionRules {
    // Prioridades (0–100): mate e fim de partida passam por cima de humor de vantagem.
    private const val P_MATE = 90
    private const val P_GAME_OVER = 85
    const val P_ERROR = 80
    private const val P_TACTIC = 80
    private const val P_PRESSURE = 70
    private const val P_FREE_PIECE = 60
    private const val P_WELCOME = 50
    private const val P_LESSON = 40
    private const val P_GOOD_MOVE = 35
    private const val P_MOOD = 30

    private const val SHORT = 1_200L
    private const val MEDIUM = 2_500L
    private const val LONG = 3_500L

    /** Chance do jogador (%) abaixo da qual a Sarah está claramente melhor, e acima da qual está claramente pior. */
    private const val TUTOR_AHEAD = 35.0
    private const val CLEAR_TUTOR_AHEAD = 25.0
    private const val CLEAR_PLAYER_AHEAD = 85.0

    fun forMove(i: MoveInsight): Cue? {
        val win = i.read?.winPct
        val severe = i.quality == MoveQuality.BLUNDER || i.quality == MoveQuality.MISTAKE
        return when {
            // Jogador ameaça mate / tem mate na linha: a Sarah, que é a ameaçada, se assusta.
            (!i.isPlayer && i.read?.mateIn != null) || (i.isPlayer && i.has(Concept.MATE_THREAT)) -> Cue.of(SCARED, LONG, P_MATE)
            // Erro grave do jogador: preocupada, ou desafiadora quando a Sarah ganha vantagem com ele.
            i.isPlayer && (severe || i.has(Concept.HANGS_PIECE)) ->
                Cue.of(if (win != null && win <= TUTOR_AHEAD) CHALLENGING else WORRIED, MEDIUM, P_ERROR)
            // O jogador pega uma peça que ela deixou solta: irada, curta.
            i.isPlayer && i.has(Concept.CAPTURES_HANGING) && !severe -> Cue.of(ANGRY, SHORT, P_FREE_PIECE)
            // Erro grave da própria Sarah.
            !i.isPlayer && severe -> Cue.of(WORRIED, MEDIUM, P_FREE_PIECE)
            // Lance bom do jogador (sem fala): comemora, ou se surpreende quando era o único lance.
            i.isPlayer && i.quality == MoveQuality.ONLY_MOVE -> Cue.of(SURPRISED, SHORT, P_GOOD_MOVE)
            i.isPlayer && (i.quality == MoveQuality.BEST || i.quality == MoveQuality.EXCELLENT) -> Cue.of(CELEBRATING, SHORT, P_GOOD_MOVE)
            win != null && win <= CLEAR_TUTOR_AHEAD -> Cue.of(CONFIDENT, LONG, P_MOOD)
            win != null && win >= CLEAR_PLAYER_AHEAD -> Cue.of(WORRIED, MEDIUM, P_MOOD)
            else -> null
        }
    }

    fun forUtterance(spec: UtteranceSpec, line: VoiceLine?): Cue? {
        val clip = line?.clips?.last() // o bordão não decide o rosto, a frase sim
        Expression.byId(clip?.expression)?.let { return Cue.of(it, LONG, P_PRESSURE) }
        return byEvent(spec) ?: fromTag(clip?.tag)?.let { Cue.of(it, LONG, P_MOOD) }
    }

    fun forGameOver(playerScore: Double?): Cue = when (playerScore) {
        1.0 -> Cue.of(CELEBRATING, 6_000, P_GAME_OVER)
        0.0 -> Cue.of(WELCOMING, LONG, P_GAME_OVER)
        else -> Cue.of(NEUTRAL, LONG, P_GAME_OVER)
    }

    /** Tag de voz do catálogo → expressão; tag desconhecida não decide nada. */
    fun fromTag(tag: String?): Expression? = when (tag?.trim()?.lowercase()) {
        "warm" -> WELCOMING
        "concerned" -> WORRIED
        "excited", "happy" -> CELEBRATING
        "thoughtful" -> THINKING
        "playful" -> CONFIDENT
        "calm" -> NEUTRAL
        else -> null
    }

    private fun byEvent(s: UtteranceSpec): Cue? = when {
        s.event == CommentaryEvent.T1 -> Cue(listOf(Step(SURPRISED, SHORT), Step(CELEBRATING, MEDIUM)), P_TACTIC)
        s.event == CommentaryEvent.T2 && s.detail?.startsWith("mate") == true -> Cue.of(SCARED, LONG, P_MATE)
        s.event == CommentaryEvent.A1 -> Cue.of(CHALLENGING, LONG, P_GAME_OVER)
        s.event == CommentaryEvent.A2 -> Cue.of(CHALLENGING, MEDIUM, P_PRESSURE)
        s.event == CommentaryEvent.T4 -> Cue.of(CONFIDENT, MEDIUM, P_LESSON)
        s.event == CommentaryEvent.F3 -> if (s.detail == "good") Cue.of(SURPRISED, MEDIUM, P_PRESSURE) else Cue.of(CONFIDENT, MEDIUM, P_PRESSURE)
        s.event == CommentaryEvent.F2 && s.detail == "worse" -> Cue.of(CONFIDENT, LONG, P_LESSON)
        s.intent == Intent.TAKEBACK -> Cue.of(WELCOMING, MEDIUM, P_WELCOME)
        s.intent == Intent.START || s.intent == Intent.RESUME -> Cue.of(WELCOMING, LONG, P_WELCOME)
        s.intent == Intent.GAME_OVER -> forGameOver(
            when (s.detail?.substringBefore(':')) { "vitoria" -> 1.0; "derrota" -> 0.0; "empate" -> 0.5; else -> null },
        )
        else -> null
    }
}
