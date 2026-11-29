package app.chesstier.coach.writer

import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext

/**
 * Uma entrada do pacote de voz: o [id] estável do catálogo (`TATICA.garfo.2`) e o texto que ela diz.
 * [tag] é a tag de voz (`warm`, `concerned`...) e [expression] a expressão explícita do rosto (#622); ambas opcionais.
 */
data class VoiceClip(val id: String, val text: String, val tag: String? = null, val expression: String? = null)

/**
 * Uma fala do comentarista (spec #561, seção 6.3): uma ou duas entradas do pacote (o bordão, opcional, e a frase),
 * mais o [detail] silencioso. O app toca o áudio de cada clipe pelo id; sem áudio, mostra o [text] e segue calado.
 *
 * O [text] do balão é exatamente o que os clipes dizem (princípio da #95). Casa e peça só aparecem no [detail], que nunca é falado.
 */
data class VoiceLine(val clips: List<VoiceClip>, val detail: String? = null) {
    init { require(clips.size in 1..2) { "uma fala leva uma ou duas entradas do pacote: $clips" } }

    /** Os ids na ordem em que tocam (bordão primeiro). */
    val ids: List<String> get() = clips.map { it.id }

    /** O id da frase (a última entrada); o bordão, quando há, vem antes. */
    val lineId: String get() = clips.last().id

    val text: String get() = clips.joinToString(" ") { it.text }
}

/** Redator que, além do texto, devolve a [VoiceLine] amarrada às ids do catálogo. */
interface LineWriter : CoachWriter {
    /** Null quando o catálogo não cobre a fala (o chamador cai no banco de frases). */
    suspend fun writeLine(spec: UtteranceSpec, ctx: WriterContext): VoiceLine?

    /** Fala fixa do catálogo (`FAMILIA.chave`, sem espaços) de [coachId], sem repetir [avoid]; null se o coach não tem catálogo ou a chave (#651). */
    suspend fun fixedClip(coachId: String, family: String, key: String, avoid: String? = null): VoiceClip? = null

    /** A fala do catálogo de [coachId] pelo id exato (`OPINIAO.queen_early_poor.1`); null se não existe. Só o atalho de debug usa. */
    suspend fun clipById(coachId: String, id: String): VoiceClip? = null
}
