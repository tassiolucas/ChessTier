package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.concurrent.Volatile

/**
 * Linhas teóricas conhecidas (UCI). Um lance é "de livro" quando a posição até ele
 * é uma posição de alguma dessas linhas (transposições valem; compara a posição, não a sequência). A tabela cresce na #4 (detectores de conceito).
 */
object OpeningBook {
    internal val lines = listOf(
        "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1",
        "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d4",
        "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3",
        "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4",
        "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3",
        "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4",
        "e2e4 e7e6 d2d4 d7d5 b1c3",
        "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4",
        "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6",
        "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6",
        "d2d4 d7d5 c1f4 g8f6 e2e3 e7e6 g1f3",
        "d2d4 g8f6 c1f4 d7d5 e2e3",
        "d2d4 g8f6 c2c4 e7e6 g1f3 d7d5",
        "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6",
        "c2c4 e7e5 b1c3 g8f6",
        "g1f3 d7d5 g2g3 g8f6 f1g2",
    ).map { it.split(' ') }

    /** Nome da abertura pelo prefixo mais longo conhecido (só fatos, sem frase). */
    internal val names = listOf(
        "e2e4 e7e5 g1f3 b8c6 f1b5" to "Espanhola",
        "e2e4 e7e5 g1f3 b8c6 f1c4" to "Italiana",
        "e2e4 e7e5 g1f3 b8c6 d2d4" to "Escocesa",
        "e2e4 e7e5" to "Aberta",
        "e2e4 c7c5" to "Siciliana",
        "e2e4 e7e6" to "Francesa",
        "e2e4 c7c6" to "Caro-Kann",
        "d2d4 d7d5 c2c4" to "Gambito da Dama",
        "d2d4 d7d5 c1f4" to "Sistema de Londres",
        "d2d4 g8f6 c1f4" to "Sistema de Londres",
        "d2d4 g8f6 c2c4 g7g6" to "Índia do Rei",
        "d2d4 g8f6 c2c4" to "Defesa Índia",
        "c2c4" to "Inglesa",
        "g1f3" to "Réti",
    ).map { it.first.split(' ') to it.second }

    /** Posições conhecidas do livro e o nome de cada uma, construídos por posição para reconhecer transposições. */
    private val index: Index by lazy { buildIndex() }

    /** Nome da abertura e o tamanho (em meios-lances) da sequência que o define; maior = mais específico. */
    data class OpeningName(val name: String, val plies: Int) {
        /** Nome de família, que ainda não diz qual abertura é ("Aberta" = 1.e4 e5): não vale a pena anunciar. */
        val isGeneric: Boolean get() = name in GENERIC_NAMES
    }

    private val GENERIC_NAMES = setOf("Aberta", "Abertura do Peão do Rei", "Abertura do Peão da Dama", "Peão do Rei", "Peão da Dama")

    private class Index(val bookKeys: Set<String>, val named: Map<String, OpeningName>)

    /** Livro completo (Lichess) quando o app o carregou; até lá valem as linhas embutidas acima. */
    @Volatile
    private var installed: OpeningIndex? = null

    /**
     * Espera a carga do livro completo; o app liga isto ao carregador. O `moves=` de debug joga os lances na hora e, sem esperar,
     * a abertura é lida no livro embutido (a Vienense 1.e4 e5 2.Nc3 nem é teoria nele, #766). Padrão: não espera.
     */
    @Volatile
    var awaitFullBook: suspend () -> Unit = {}

    /** Troca o livro embutido pelo catálogo. Idempotente: instalar de novo só substitui. */
    fun install(index: OpeningIndex) { installed = index }

    /** Volta ao livro embutido (testes). */
    internal fun uninstall() { installed = null }

    /**
     * Roda [block] com o livro embutido e devolve o que estava instalado ao sair. O livro completo é estado do processo: quem
     * carregou antes (o app, ou um teste que monta o redator padrão) muda nome e "saiu da teoria" de quem vier depois. O gate de
     * prints usa isto para que o balão do print não dependa de quais testes rodaram antes na mesma JVM (#741).
     */
    fun <T> withEmbeddedBook(block: () -> T): T {
        val previous = installed
        installed = null
        try { return block() } finally { installed = previous }
    }

    /** Nome do caminho: o mais específico conhecido (veja [mostSpecificName]). */
    fun name(movesUci: List<String>): String? = mostSpecificName(movesUci)?.name

    /**
     * O nome mais específico conhecido para a linha jogada. Procura por posição (transposições valem):
     * vale o da posição mais avançada do caminho que tenha nome, então sair do livro não apaga o nome.
     * null se não há nome ou se algum lance é ilegal.
     */
    fun mostSpecificName(movesUci: List<String>): OpeningName? =
        installed?.mostSpecificName(movesUci) ?: positionKeys(movesUci)?.mapNotNull { index.named[it] }?.lastOrNull()

    /** O lance está no livro quando a posição (com o mesmo número de meios-lances) é de alguma linha conhecida. */
    fun isBook(movesUci: List<String>): Boolean =
        installed?.isBook(movesUci) ?: (movesUci.isNotEmpty() && positionKeys(movesUci)?.let { it.last() in index.bookKeys } == true)

    /** Chave de cada posição ao longo de [movesUci] (sem contadores de lance, com o ply); null se um lance for ilegal. */
    private fun positionKeys(movesUci: List<String>): List<String>? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val keys = mutableListOf<String>()
        for ((i, uci) in movesUci.withIndex()) {
            val move = Move.fromUci(uci) ?: return null
            if (!game.applyMove(move)) return null
            keys += "${i + 1}|${game.positionKey()}"
        }
        return keys
    }

    private fun buildIndex(): Index {
        val bookKeys = mutableSetOf<String>()
        val named = mutableMapOf<String, OpeningName>()
        fun learn(sequence: List<String>, inBook: Boolean) {
            val keys = positionKeys(sequence) ?: error("Livro com lance ilegal: $sequence")
            keys.forEachIndexed { i, key ->
                if (inBook) bookKeys += key
                val prefixName = namePrefix(sequence.subList(0, i + 1)) ?: return@forEachIndexed
                val known = named[key]
                if (known == null || prefixName.plies > known.plies) named[key] = prefixName
            }
        }
        lines.forEach { learn(it, inBook = true) }
        names.forEach { (sequence, _) -> learn(sequence, inBook = false) }
        return Index(bookKeys, named)
    }

    /** Nome pelo maior prefixo (da sequência exata) que tenha nome. */
    private fun namePrefix(movesUci: List<String>): OpeningName? = names
        .filter { (line, _) -> movesUci.size >= line.size && movesUci.subList(0, line.size) == line }
        .maxByOrNull { it.first.size }?.let { OpeningName(it.second, it.first.size) }
}
