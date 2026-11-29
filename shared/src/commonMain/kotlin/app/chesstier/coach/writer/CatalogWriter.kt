package app.chesstier.coach.writer

import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Redator por catálogo (#577, spec #561 seções 6.3 e 7.2): a fala é uma frase inteira do [EventCatalog], sem espaços para preencher,
 * com um bordão antes em 1 de cada 3 falas (nunca em duas seguidas) e o detalhe silencioso (casa e peça) à parte.
 *
 * Variação: nenhuma frase (nem bordão) repete dentro de [window] meios-lances; se a chave inteira já foi dita na janela, volta a mais antiga.
 * Intenção que o catálogo não cobre devolve null em [writeLine]; [write] devolve o texto do balão, que é o falado.
 */
class CatalogWriter(
    private val catalog: EventCatalog,
    private val random: Random,
    private val window: Int = 30,
    private val flourishOneIn: Int = 3,
) : LineWriter {
    private val mutex = Mutex()
    private val usedAt = mutableMapOf<String, Int>()
    private var lastPly = 0
    private var flourishedLast = false

    override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = writeLine(spec, ctx)?.text

    override suspend fun writeLine(spec: UtteranceSpec, ctx: WriterContext): VoiceLine? = mutex.withLock {
        val ply = spec.insight?.ply ?: (lastPly + 1)
        val phrase = CatalogKeys.openingName(spec, catalog)?.let { pick(listOf(it), ply) }
            ?: CatalogKeys.candidates(spec).firstNotNullOfOrNull { key ->
                // Id exato (a lição `REV.licao.11` é uma fala só, ligada ao motivo); senão, as variações da chave.
                catalog[key]?.let { return@firstNotNullOfOrNull pick(listOf(it), ply) }
                val (family, name) = key.substringBefore('.') to key.substringAfter('.')
                catalog.variants(family, name).takeIf { it.isNotEmpty() }?.let { pick(it, ply) }
            }
            ?: return@withLock null
        usedAt[phrase.id] = ply
        lastPly = ply
        val flourish = flourishFor(spec, ply)
        flourishedLast = flourish != null
        VoiceLine(listOfNotNull(flourish, phrase), CatalogKeys.detail(spec))
    }

    fun byId(id: String): VoiceClip? = catalog[id]

    /** Fala fixa fora do diretor (aviso, boas-vindas, dica de tela): variação sorteada que não repete [avoid]. */
    fun fixed(family: String, key: String, avoid: String? = null): VoiceClip? = catalog.fixed(family, key, avoid) { random.nextInt(it) }

    /** Uma variação que não saiu na janela; sem nenhuma assim, a dita há mais tempo. */
    private fun pick(options: List<VoiceClip>, ply: Int): VoiceClip {
        val fresh = options.filter { usedAt[it.id]?.let { at -> ply - at >= window } ?: true }
        return if (fresh.isNotEmpty()) fresh[random.nextInt(fresh.size)] else options.minBy { usedAt.getValue(it.id) }
    }

    private fun flourishFor(spec: UtteranceSpec, ply: Int): VoiceClip? {
        val kind = CatalogKeys.flourish(spec) ?: return null
        val options = catalog.flourishes(kind.id).takeIf { it.isNotEmpty() } ?: return null
        if (flourishedLast || random.nextInt(flourishOneIn) != 0) return null
        return pick(options, ply).also { usedAt[it.id] = ply }
    }
}
