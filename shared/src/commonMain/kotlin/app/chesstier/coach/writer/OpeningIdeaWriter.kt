package app.chesstier.coach.writer

import app.chesstier.analysis.OpeningIdea
import app.chesstier.analysis.OpeningIdeas
import app.chesstier.analysis.OpeningNames
import app.chesstier.analysis.Side
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Acrescenta à fala que nomeia a abertura a ideia da família (o plano do lado do jogador), uma vez por
 * família por partida. [ideas] devolve null enquanto o `ideas.json` ainda carrega: a fala sai só com o
 * nome e a ideia pode entrar numa fala seguinte. Uma nova partida (START/RESUME) zera o que já foi dito.
 */
class OpeningIdeaWriter(
    private val delegate: CoachWriter,
    private val ideas: () -> OpeningIdeas?,
) : LineWriter {
    private companion object { val HEADS = listOf("Abertura", "Defesa") }

    private val mutex = Mutex()
    private val told = mutableSetOf<String>()

    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? {
        val text = delegate.write(spec, ctx)
        return when (spec.intent) {
            Intent.START, Intent.RESUME -> text.also { mutex.withLock { told.clear() } }
            Intent.NAME_OPENING -> text?.let { withIdea(it, spec) } ?: text
            else -> text
        }
    }

    /**
     * A fala do catálogo com os ids das entradas do pacote de voz (#640). Sem este método o `TrainingFacade` não via um [LineWriter]
     * aqui, escrevia só o texto e a voz achava o MP3 apenas por hash do texto inteiro: bordão + frase davam sempre "miss".
     *
     * A ideia da abertura (#651): a fala do nome ganha um segundo clipe, a fala falada da família (`IDEIA.<chave>.1`, sem casa nem lance), e o plano
     * concreto do lado da pessoa, com as casas, vai no detalhe silencioso. Uma fala só leva dois clipes: com bordão não há lugar e a família
     * continua livre. Sem a fala da família no catálogo, a fala sai só com o clipe do nome.
     */
    override suspend fun writeLine(spec: UtteranceSpec, ctx: WriterContext): VoiceLine? {
        val line = (delegate as? LineWriter)?.writeLine(spec, ctx) ?: return null
        if (spec.intent == Intent.START || spec.intent == Intent.RESUME) mutex.withLock { told.clear() }
        if (spec.intent != Intent.NAME_OPENING) return line
        return mutex.withLock {
            val telling = ideaToTell(spec) ?: return@withLock line
            val clip = (delegate as LineWriter).fixedClip(ctx.coach.id, "IDEIA", telling.idea.voiceKey) ?: return@withLock line // sem a fala da família, o nome sai com o clipe dele (antes saía sem id e a Sarah ficava muda)
            if (line.clips.size > 1) return@withLock line
            told += telling.idea.family
            VoiceLine(line.clips + clip, listOfNotNull(line.detail, telling.sentence).joinToString(" · "))
        }
    }

    override suspend fun fixedClip(coachId: String, family: String, key: String, avoid: String?): VoiceClip? =
        (delegate as? LineWriter)?.fixedClip(coachId, family, key, avoid)

    override suspend fun clipById(coachId: String, id: String): VoiceClip? = (delegate as? LineWriter)?.clipById(coachId, id)

    private suspend fun withIdea(text: String, spec: UtteranceSpec): String? = mutex.withLock {
        val telling = ideaToTell(spec) ?: return@withLock null
        told += telling.idea.family
        "$text ${telling.sentence}"
    }

    private class Telling(val idea: OpeningIdea, val sentence: String)

    /** A ideia e a frase do plano que ainda não foram ditas nesta partida; chamar com o [mutex] tomado. */
    private fun ideaToTell(spec: UtteranceSpec): Telling? {
        val openingName = spec.focus?.detail ?: return null
        val idea = ideas()?.ideas?.firstOrNull { matches(openingName, it) } ?: return null
        val sentence = ownPlan(idea, spec) ?: return null
        return Telling(idea, sentence).takeIf { idea.family !in told }
    }

    /**
     * O nome é da família ou de uma variação dela ("Defesa Siciliana, Variante Najdorf"). O livro embutido, que vale
     * enquanto o completo carrega, diz só "Italiana" ou "Siciliana": sem palavra-cabeça casa com qualquer família de
     * mesmo resto; com palavra-cabeça só casa com a família de mesma cabeça ("Defesa Inglesa" não é a Abertura Inglesa).
     */
    private fun matches(openingName: String, idea: OpeningIdea): Boolean {
        val (familyHead, family) = split(OpeningNames.translate(idea.family))
        val (nameHead, name) = split(openingName)
        return (name == family || name.startsWith("$family,")) && (nameHead == null || nameHead == familyHead)
    }

    private fun split(name: String): Pair<String?, String> {
        val head = HEADS.firstOrNull { name.startsWith("$it ") } ?: return null to name
        return head to name.removePrefix("$head ")
    }

    private fun ownPlan(idea: OpeningIdea, spec: UtteranceSpec): String? {
        val insight = spec.insight ?: return null
        val playerSide = if (insight.isPlayer) insight.mover else if (insight.mover == Side.WHITE) Side.BLACK else Side.WHITE
        return if (playerSide == Side.WHITE) idea.white else idea.black
    }
}
