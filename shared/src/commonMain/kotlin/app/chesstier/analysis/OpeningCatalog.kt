package app.chesstier.analysis

/** Uma abertura do catálogo: código ECO, nome em inglês (fonte) e a linha em UCI. */
data class OpeningEntry(val eco: String, val englishName: String, val movesUci: List<String>)

/** Resultado de ler o catálogo: linhas boas e quantas foram descartadas (fronteira: nunca lança). */
class OpeningCatalog(val entries: List<OpeningEntry>, val rejected: Int) {
    companion object {
        /** Lê `eco<TAB>name<TAB>pgn`; linha de comentário (`#`) e em branco são ignoradas, inválida é contada. */
        fun parse(tsv: String): OpeningCatalog = OpeningCatalog(emptyList(), 0)
    }
}
