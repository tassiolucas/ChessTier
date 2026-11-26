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
     * A ideia da abertura é texto novo que o pacote não tem: quando ela vai entrar, devolve null e a fala sai por [write].
     */
    override suspend fun writeLine(spec: UtteranceSpec, ctx: WriterContext): VoiceLine? {
        val line = (delegate as? LineWriter)?.writeLine(spec, ctx) ?: return null
        if (spec.intent == Intent.START || spec.intent == Intent.RESUME) mutex.withLock { told.clear() }
        if (spec.intent == Intent.NAME_OPENING && mutex.withLock { ideaToTell(spec) } != null) return null
        return line
    }

    override suspend fun fixedClip(coachId: String, family: String, key: String, avoid: String?): VoiceClip? =
        (delegate as? LineWriter)?.fixedClip(coachId, family, key, avoid)

    private suspend fun withIdea(text: String, spec: UtteranceSpec): String? = mutex.withLock {
        val (family, sentence) = ideaToTell(spec) ?: return@withLock null
        told += family
        "$text $sentence"
    }

    /** Família e frase da ideia que ainda não foi dita nesta partida; chamar com o [mutex] tomado. */
    private fun ideaToTell(spec: UtteranceSpec): Pair<String, String>? {
        val openingName = spec.focus?.detail ?: return null
        val idea = ideas()?.ideas?.firstOrNull { matches(openingName, it) } ?: return null
        val sentence = ownPlan(idea, spec) ?: return null
        return (idea.family to sentence).takeIf { idea.family !in told }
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
