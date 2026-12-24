package app.chesstier.chest

import app.chesstier.data.KeyValueStore
import app.chesstier.xp.XpSource
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Baú com recompensas variáveis (AC-TRE-31, #977). Os itens são SÓ visuais: nunca dão vantagem no jogo (sem dica, vida,
 * Elo, XP extra nem desbloqueio de lição). Repetido vira XP.
 *
 * Tabela de chances (a mesma do livro de aceite): comum 70%, raro 25%, épico 5%; dentro da raridade, sorteio uniforme.
 * XP do item repetido: comum 10, raro 25, épico 50.
 */
enum class ChestRarity(val percent: Int, val duplicateXp: Int) { COMMON(70, 10), RARE(25, 25), EPIC(5, 50) }

/** O que o item é: tabuleiro (conjunto comum), conjunto de peças de tutor, retrato de tutor ou fala rara do tutor. */
enum class ChestKind { BOARD, PIECES, PORTRAIT, LINE }

/** Quando o baú abre: ao fechar o Treino de hoje, ao tirar 3 estrelas pela primeira vez numa lição, ao vencer a prova do andar. */
enum class ChestTrigger { WORKOUT, THREE_STARS, EXAM }

/** [ref] é o que já existe no app: id do conjunto de tabuleiro (BOARD) ou id do tutor (PIECES, PORTRAIT, LINE); [text] é a fala. */
data class ChestItem(val id: String, val kind: ChestKind, val rarity: ChestRarity, val ref: String, val text: String? = null)

object ChestCatalog {
    private fun board(set: String, r: ChestRarity) = ChestItem("board:$set", ChestKind.BOARD, r, set)
    private fun pieces(tutor: String, r: ChestRarity) = ChestItem("pieces:$tutor", ChestKind.PIECES, r, tutor)
    private fun portrait(tutor: String, r: ChestRarity) = ChestItem("portrait:$tutor", ChestKind.PORTRAIT, r, tutor)
    private fun line(tutor: String, n: Int, r: ChestRarity, text: String) = ChestItem("line:$tutor:$n", ChestKind.LINE, r, tutor, text)

    private val C = ChestRarity.COMMON
    private val R = ChestRarity.RARE
    private val E = ChestRarity.EPIC

    val items: List<ChestItem> = listOf(
        board("spatial", C), board("papercut", C), board("totoy", C), board("firi", C), board("celtic", C),
        board("rhosgfx", R), board("fantasy", R), board("kiwen", R), board("formas", R), board("tinteiro", R),
        // Retrato só de tutor com arte no app (bust ou bust_hd); carol, roberto, thiele e igor voltam quando a arte existir.
        portrait("sarah", C), portrait("raffi", C),
        pieces("raffi", R), pieces("carol", R), pieces("roberto", E), pieces("thiele", E), pieces("igor", E),
        line("sarah", 1, R, "Todo mestre já foi alguém que não sabia mover o cavalo."),
        line("raffi", 1, R, "Calma não é lentidão. É escolher o lance antes de a pressa escolher por você."),
        line("carol", 1, R, "A posição não mente: quem olha com paciência sempre acha o plano."),
        line("roberto", 1, E, "Um erro bem entendido vale mais do que dez acertos por sorte."),
        line("igor", 1, E, "No xadrez, o tempo é uma peça. Quem sabe gastá-lo já está na frente."),
    )

    private val byId = items.associateBy { it.id }
    fun of(id: String): ChestItem? = byId[id]
}

/** Resultado de abrir um baú: o item, se já era da pessoa e o XP que o repetido vira. */
data class ChestOpening(val trigger: ChestTrigger, val item: ChestItem, val duplicate: Boolean, val xp: Int)

object ChestDraw {
    /** A raridade de um sorteio de 0..99, pela tabela 70/25/5. */
    fun rarityOf(roll: Int): ChestRarity {
        var edge = 0
        for (r in ChestRarity.entries) { edge += r.percent; if (roll < edge) return r }
        return ChestRarity.entries.last()
    }

    /** Sorteia o item: uma jogada para a raridade, outra para o item dentro dela. Determinístico com [random] injetado. */
    fun draw(random: Random, owned: Set<String>): ChestOpening {
        val rarity = rarityOf(random.nextInt(100))
        val pool = ChestCatalog.items.filter { it.rarity == rarity }
        val item = pool[random.nextInt(pool.size)]
        return resolve(item, owned)
    }

    fun resolve(item: ChestItem, owned: Set<String>, trigger: ChestTrigger = ChestTrigger.WORKOUT): ChestOpening {
        val dup = item.id in owned
        return ChestOpening(trigger, item, dup, if (dup) item.rarity.duplicateXp else 0)
    }
}

@Serializable
private data class ChestBook(val owned: List<String> = emptyList(), val fresh: List<String> = emptyList())

/** O que a pessoa tem do baú e o que ainda está marcado "novo" na aba Colecionáveis; guardado junto do progresso local. */
class ChestStore(private val store: KeyValueStore) {
    private val _owned = MutableStateFlow(emptySet<String>())
    private val _fresh = MutableStateFlow(emptySet<String>())
    val owned: StateFlow<Set<String>> = _owned
    val fresh: StateFlow<Set<String>> = _fresh

    init {
        val book = store.getString(KEY)?.let { runCatching { json.decodeFromString(ChestBook.serializer(), it) }.getOrNull() } ?: ChestBook()
        _owned.value = book.owned.filter { ChestCatalog.of(it) != null }.toSet() // fronteira: o que não existe mais no catálogo sai
        _fresh.value = book.fresh.filter { it in _owned.value }.toSet()
    }

    /** Abre um baú: sorteia, guarda o item novo (marcado "novo") e devolve o resultado. O XP do repetido é de quem chama. */
    fun open(trigger: ChestTrigger, random: Random): ChestOpening {
        val opening = ChestDraw.draw(random, _owned.value).copy(trigger = trigger)
        if (!opening.duplicate) {
            _owned.value = _owned.value + opening.item.id
            _fresh.value = _fresh.value + opening.item.id
            save()
        }
        return opening
    }

    fun markSeen(id: String) {
        if (id !in _fresh.value) return
        _fresh.value = _fresh.value - id
        save()
    }

    private fun save() {
        runCatching { store.putString(KEY, json.encodeToString(ChestBook.serializer(), ChestBook(_owned.value.toList(), _fresh.value.toList()))) }
    }

    private companion object {
        const val KEY = "chest_book"
        val json = Json { ignoreUnknownKeys = true }
    }
}
