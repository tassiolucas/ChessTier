package app.chesstier.analysis

/**
 * Linhas teóricas conhecidas (UCI). Um lance é "de livro" quando a sequência até ele
 * é começo de uma dessas linhas. A tabela cresce na #4 (detectores de conceito).
 */
object OpeningBook {
    private val lines = listOf(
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
    private val names = listOf(
        "e2e4 e7e5 g1f3 b8c6 f1b5" to "Espanhola",
        "e2e4 e7e5 g1f3 b8c6 f1c4" to "Italiana",
        "e2e4 e7e5 g1f3 b8c6 d2d4" to "Escocesa",
        "e2e4 e7e5" to "Aberta",
        "e2e4 c7c5" to "Siciliana",
        "e2e4 e7e6" to "Francesa",
        "e2e4 c7c6" to "Caro-Kann",
        "d2d4 d7d5 c2c4" to "Gambito da Dama",
        "d2d4 d7d5 c1f4" to "Sistema London",
        "d2d4 g8f6 c1f4" to "Sistema London",
        "d2d4 g8f6 c2c4 g7g6" to "Índia do Rei",
        "d2d4 g8f6 c2c4" to "Defesa Índia",
        "c2c4" to "Inglesa",
        "g1f3" to "Réti",
    ).map { it.first.split(' ') to it.second }

    fun name(movesUci: List<String>): String? = names
        .filter { (line, _) -> movesUci.size >= line.size && movesUci.subList(0, line.size) == line }
        .maxByOrNull { it.first.size }?.second

    fun isBook(movesUci: List<String>): Boolean =
        movesUci.isNotEmpty() && lines.any { line -> line.size >= movesUci.size && line.subList(0, movesUci.size) == movesUci }
}
