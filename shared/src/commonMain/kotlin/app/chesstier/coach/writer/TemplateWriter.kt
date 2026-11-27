package app.chesstier.coach.writer

import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.Tone
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.insight.Concept
import app.chesstier.insight.PIN_RECOGNITION
import app.chesstier.platform.logError
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Redator offline: escolhe uma variação do [PhraseBank] para a intenção, preenche os espaços
 * com concordância de gênero e devolve o texto (com os termos marcados em `[[…]]`).
 *
 * Busca em duas camadas: a chave do conceito e, se não houver frase aproveitável, a geral da intenção.
 * Sem nada, cai no [fallback] ([BasicCoachWriter]).
 *
 * Variação: nunca repete o mesmo texto dentro das últimas [window] falas (as deste redator mais as
 * de [WriterContext.recent]); e, por chave, evita as variações usadas há pouco. O [Tone] e a
 * [CoachVoice] pesam as variações marcadas `warm`, `dry`, `funny` e `stern`.
 */
class TemplateWriter(
    private val bank: PhraseBank,
    private val random: Random,
    private val fallback: CoachWriter = BasicCoachWriter(),
    private val window: Int = 10,
) : CoachWriter {
    private val mutex = Mutex()
    private val spoken = ArrayDeque<String>()
    private val usedByKey = mutableMapOf<String, ArrayDeque<String>>()

    /** Chave ("INTENT/conceito") da última frase escolhida; serve aos testes de cobertura. */
    var lastKey: String? = null
        private set

    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? =
        writeOrNull(spec, ctx) ?: fallback.write(spec, ctx)

    /** Como [write], mas devolve null (em vez do texto provisório) quando o banco não tem frase. */
    suspend fun writeOrNull(spec: UtteranceSpec, ctx: WriterContext): String? = mutex.withLock {
        val slots = SlotValues(spec, ctx)
        val avoid = HashSet<String>(spoken)
        ctx.recent.take(window).mapTo(avoid) { normalize(it) }
        var stale: List<Candidate> = emptyList()
        for (key in keysFor(spec)) {
            val candidates = candidatesFor(spec, ctx, slots, key)
            val fresh = candidates.filter { normalize(it.text) !in avoid }
            if (fresh.isEmpty()) {
                if (stale.isEmpty()) stale = candidates
                continue
            }
            return@withLock choose(spec, ctx, fresh).also(::remember).text
        }
        // Tudo o que havia foi dito há pouco: reaproveita a mais antiga.
        val oldest = stale.minByOrNull { c -> spoken.lastIndexOf(normalize(c.text)).let { if (it < 0) Int.MAX_VALUE else it } }
            ?: return@withLock null
        remember(oldest)
        oldest.text
    }

    // ---------- Busca ----------

    /** [key] = "INTENT/chave", para lembrar o que já foi usado em cada chave. */
    private class Candidate(val key: String, val phrase: Phrase, val text: String, val hasName: Boolean)

    /** Da chave mais específica à geral; a chave de reconhecimento só cai na do conceito (PIN) se o banco não a tiver. */
    private fun keysFor(spec: UtteranceSpec): List<String> {
        val key = keyOf(spec)
        val conceptKey = spec.focus?.concept?.name?.takeIf { key == PIN_RECOGNITION_KEY && bank.all(spec.intent, key).isEmpty() }
        return listOfNotNull(key, conceptKey, PhraseBank.GENERIC).distinct()
    }

    private fun candidatesFor(spec: UtteranceSpec, ctx: WriterContext, slots: SlotValues, key: String): List<Candidate> {
        val addressing = spec.addressByName && ctx.addressName != null
        return bank.variations(spec.intent, key, spec.tone).mapNotNull { phrase ->
            val hasName = "nome" in SlotSyntax.slotsIn(phrase.text)
            if (hasName && !addressing && ctx.addressName != null) return@mapNotNull null
            // Sem nome cadastrado a frase perde o vocativo; se não dá para tirá-lo sem quebrar, não serve.
            val template = if (hasName && ctx.addressName == null) withoutVocative(phrase.text) ?: return@mapNotNull null else phrase.text
            val text = render(template, slots, ctx.coach.feminine) ?: return@mapNotNull null
            Candidate("${spec.intent}/$key", phrase, text, hasName)
        }
    }

    private fun choose(spec: UtteranceSpec, ctx: WriterContext, fresh: List<Candidate>): Candidate {
        val addressing = spec.addressByName && ctx.addressName != null
        val history = usedByKey[fresh.first().key].orEmpty()
        val avoidLast = history.takeLast(minOf(fresh.size / 2, 4)).toSet()
        val weights = fresh.map { c ->
            var w = toneWeight(c.phrase, spec.tone, ctx.coach.voice)
            if (c.phrase.text in avoidLast) w *= 0.05
            if (addressing && c.hasName) w *= 4.0
            w
        }
        var roll = random.nextDouble() * weights.sum()
        var picked = fresh.last()
        for ((i, c) in fresh.withIndex()) {
            roll -= weights[i]
            if (roll <= 0) { picked = c; break }
        }
        return if (addressing && !picked.hasName) {
            Candidate(picked.key, picked.phrase, withNamePrefix(picked.text, ctx.addressName.orEmpty()), false)
        } else {
            picked
        }
    }

    private fun remember(c: Candidate) {
        lastKey = c.key
        spoken.addLast(normalize(c.text))
        while (spoken.size > window) spoken.removeFirst()
        val history = usedByKey.getOrPut(c.key) { ArrayDeque() }
        history.addLast(c.phrase.text)
        while (history.size > window) history.removeFirst()
    }

    // ---------- Escolha por tom e voz ----------

    private fun toneWeight(phrase: Phrase, tone: Tone, voice: CoachVoice): Double {
        var w = 1.0
        for (tag in phrase.tags) {
            w *= when (tag) {
                "warm" -> 0.4 + voice.warmth * 1.2
                "funny" -> 0.2 + voice.humor * 2.0
                "dry" -> 1.3 - voice.warmth
                "stern" -> 0.3 + voice.strictness * 1.4
                else -> 1.0
            }
            if (matches(tag, tone)) w *= 3.0
        }
        return w.coerceAtLeast(0.05)
    }

    private fun matches(tag: String, tone: Tone) = when (tone) {
        Tone.WARM -> tag == "warm"
        Tone.NEUTRAL -> tag == "dry"
        Tone.PLAYFUL -> tag == "funny"
        Tone.STERN -> tag == "stern"
    }

    // ---------- Texto ----------

    companion object {
        /** Chave de conceito do [spec]: o conceito em foco, o resultado (fim de partida) ou "_". */
        fun keyOf(spec: UtteranceSpec): String =
            if (spec.intent == Intent.GAME_OVER) {
                spec.detail?.substringBefore(':')?.takeIf { it in GAME_RESULTS } ?: "fim"
            } else if (spec.intent == Intent.EXPLAIN_WHY) {
                reasonsKey(spec) ?: spec.why?.key ?: PhraseBank.GENERIC
            } else if (spec.intent == Intent.PHASE_TIP || spec.intent == Intent.PLAIN_COMMENT || spec.intent in REVIEW_INTENTS ||
                spec.intent in setOf(Intent.OPINION, Intent.CORRECT_FIRST, Intent.CORRECT_AGAIN)) {
                spec.detail ?: PhraseBank.GENERIC
            } else if (spec.focus?.concept == Concept.PIN && spec.focus.detail == PIN_RECOGNITION) {
                PIN_RECOGNITION_KEY
            } else {
                spec.focus?.concept?.name ?: PhraseBank.GENERIC
            }

        /** Chave da fala com as razões de um lance bom ou do adversário (#83): jogador/adversário x uma/duas razões. */
        private fun reasonsKey(spec: UtteranceSpec): String? {
            if (spec.why !is app.chesstier.coach.explain.MoveExplanation.Positive) return null
            val who = if (spec.insight?.isPlayer == false) "OPPONENT" else "PLAYER"
            return who + if (spec.extraWhy != null) "_TWO" else "_ONE"
        }

        /** Chave do banco para a cravada absoluta só reconhecida (sem elogio); o banco pode omiti-la (cai em PIN). */
        const val PIN_RECOGNITION_KEY = "PIN_RECOGNITION"

        /** Chaves de PHASE_TIP (fase do lance) e PLAIN_COMMENT (tipo do lance), vindas de `UtteranceSpec.detail`. */
        val PHASE_KEYS = listOf("OPENING", "MIDDLEGAME", "ENDGAME")
        val PLAIN_KEYS = listOf("CAPTURE", "CHECK", "CASTLE")

        /** Revisão pós-partida: a chave vem de `UtteranceSpec.detail` (REVIEW_RESULT usa [GAME_RESULTS]). */
        val REVIEW_INTENTS = setOf(Intent.REVIEW_RESULT, Intent.REVIEW_BEST, Intent.REVIEW_TURNING, Intent.REVIEW_FOCUS, Intent.REVIEW_MOMENT)
        val REVIEW_MOMENT_KEYS = listOf("player_gain", "player_missed", "player_costly", "player_worse", "opp_slip", "opp_strong")
        val REVIEW_TURNING_KEYS = listOf("player", "opponent")

        /** Chaves de EXPLAIN_WHY: uma por tipo de razão (#61). */
        val WHY_KEYS = app.chesstier.coach.explain.MoveExplanation.KEYS

        val GAME_RESULTS = setOf("vitoria", "derrota", "empate", "fim")

        internal fun normalize(text: String): String =
            stripTermMarks(text).lowercase().replace(Regex("""\s+"""), " ").trim()

        /** Preenche os espaços; null se algum não tem valor neste lance. */
        internal fun render(template: String, slots: SlotValues, feminine: Boolean): String? {
            var missing = false
            val filled = SlotSyntax.TOKEN.replace(template) { m ->
                val fem = m.groups[1]
                val masc = m.groups[2]
                when {
                    fem != null && masc != null -> if (feminine) fem.value else masc.value
                    else -> m.groups[3]?.value?.let { slots.value(it) } ?: run { missing = true; "" }
                }
            }
            if (missing) return null
            return capitalizeSentences(filled.replace(Regex("""\s+"""), " ").trim())
        }

        private val SQUARE_AT_START = Regex("""^[a-h][1-8](?![\p{L}\p{N}])""")

        /**
         * Maiúscula no começo do texto e depois de ponto final, exclamação e interrogação.
         * Casa de xadrez ("a3") no começo da frase fica minúscula: "A3 resolvia" seria lido como outra coisa.
         */
        internal fun capitalizeSentences(text: String): String {
            val out = StringBuilder(text.length)
            var start = true
            var prev = ' '
            for ((i, ch) in text.withIndex()) {
                if (ch == ' ' && prev in ".!?…") start = true
                if (start && ch.isLetter()) {
                    val isSquare = SQUARE_AT_START.containsMatchIn(text.substring(i, minOf(text.length, i + 3)))
                    out.append(if (isSquare) ch else ch.uppercaseChar())
                    start = false
                } else {
                    out.append(ch)
                    if (start && ch.isDigit()) start = false
                }
                prev = ch
            }
            return out.toString()
        }

        private val TRAILING_VOCATIVE = Regex("""\s*,\s*\{nome\}""")
        private val LEADING_VOCATIVE = Regex("""\{nome\}\s*,\s*""")

        /** A frase sem o vocativo (", {nome}" ou "{nome}, "); null se o nome fizer parte da frase. */
        internal fun withoutVocative(template: String): String? =
            template.replace(TRAILING_VOCATIVE, "").replace(LEADING_VOCATIVE, "").takeIf { "{nome}" !in it }

        /** "Tássio, " + frase com a 1ª letra minúscula (sem mexer em marcações de termo). */
        internal fun withNamePrefix(text: String, name: String): String {
            val i = text.indexOfFirst { it.isLetter() }
            if (i < 0) return "$name, $text"
            return "$name, " + text.substring(0, i) + text[i].lowercaseChar() + text.substring(i + 1)
        }
    }
}

/**
 * Redator que carrega o banco de frases (e o catálogo de falas, #577) na primeira fala de cada coach (a leitura de recursos é suspend).
 * Com catálogo, a fala que ele cobre sai como [VoiceLine] amarrada às ids; o que o catálogo não cobre cai no [TemplateWriter].
 * Sem banco para a coach (ou com erro de leitura), usa o [fallback]; sem catálogo, tudo sai como antes.
 */
class BankLoadingWriter(
    private val random: Random,
    private val fallback: CoachWriter = BasicCoachWriter(),
    private val warn: (String) -> Unit = { logError(it) },
    private val loadCatalog: suspend (coachId: String) -> EventCatalog? = { null },
    private val loadBank: suspend (coachId: String) -> PhraseBank?,
) : LineWriter {
    private class Loaded(val template: TemplateWriter?, val catalog: CatalogWriter?)

    private val mutex = Mutex()
    private val loaded = mutableMapOf<String, Loaded>()

    private suspend fun forCoach(id: String): Loaded = mutex.withLock {
        loaded.getOrPut(id) {
            val bank = try {
                loadBank(id)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("Banco de frases '$id' indisponível", e)
                null
            }
            // Uma vez por coach: quem não tem banco fala com o redator básico, e isso não pode passar em silêncio.
            if (bank == null) warn("AVISO: sem banco de frases para a coach '$id'; usando o redator básico (falas genéricas)")
            val catalog = try {
                loadCatalog(id)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                logError("Catálogo de falas '$id' indisponível", e)
                null
            }
            Loaded(bank?.let { TemplateWriter(it, random, fallback) }, catalog?.let { CatalogWriter(it, random) })
        }
    }

    override suspend fun writeLine(spec: UtteranceSpec, ctx: WriterContext): VoiceLine? = forCoach(ctx.coach.id).catalog?.writeLine(spec, ctx)

    override suspend fun fixedClip(coachId: String, family: String, key: String, avoid: String?): VoiceClip? =
        forCoach(coachId).catalog?.fixed(family, key, avoid)

    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? {
        val l = forCoach(ctx.coach.id)
        return l.catalog?.writeLine(spec, ctx)?.text ?: (l.template ?: fallback).write(spec, ctx)
    }
}
